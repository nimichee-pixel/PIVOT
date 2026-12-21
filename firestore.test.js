const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_123";
const CONTRACTOR_UID = "contractor_456";
const INVESTOR_UID = "investor_789";
const OUTSIDER_UID = "outsider_999";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users are denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("projects").get());
  await assertFails(unauth.collection("users").doc(OWNER_UID).get());
  await assertFails(unauth.collection("projectInvites").doc("FLIP42").get());
  await assertFails(
    unauth.collection("projects").doc("proj_1").set({
      ownerId: OWNER_UID,
      memberUids: [OWNER_UID],
      memberRoles: { [OWNER_UID]: "OWNER" },
      inviteCode: "FLIP42",
      title: "Unauth Flip",
      address: "100 Main St",
      phase: "ACQUISITION",
      purchasePrice: 200000,
      rehabBudget: 50000,
      arvEstimate: 330000,
      holdingMonths: 4,
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("User profile enforces strict PII isolation and no role escalation", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      displayName: "Alex Flip",
      email: "alex@example.com",
      preferredRole: "OWNER",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cross-user read & write must fail
  await assertFails(outsiderDb.collection("users").doc(OWNER_UID).get());
  await assertFails(
    outsiderDb.collection("users").doc(OWNER_UID).update({
      displayName: "Hacked",
      updatedAt: pastDate(),
    })
  );

  // Reject ghost field / shadow update
  await assertFails(
    ownerDb.collection("users").doc(OWNER_UID).update({
      displayName: "Alex Updated",
      isAdmin: true,
      updatedAt: pastDate(),
    })
  );
});

test("Project create, query alignment, invite join, and role boundaries", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const contractorDb = testEnv.authenticatedContext(CONTRACTOR_UID).firestore();
  const investorDb = testEnv.authenticatedContext(INVESTOR_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const ts = pastDate(10000);

  // Create project + invite
  await assertSucceeds(
    ownerDb.collection("projects").doc("proj_oak").set({
      ownerId: OWNER_UID,
      memberUids: [OWNER_UID],
      memberRoles: { [OWNER_UID]: "OWNER" },
      inviteCode: "OAK420",
      title: "Oak Street Craftsman",
      address: "412 Oak St",
      cityStateZip: "Austin, TX 78704",
      phase: "DEMO",
      mlsNumber: "MLS-88412",
      listPrice: 285000,
      sqft: 1850,
      beds: 3,
      baths: 2,
      purchasePrice: 270000,
      closingCosts: 6500,
      rehabBudget: 65000,
      arvEstimate: 440000,
      holdingMonths: 5,
      monthlyHoldingCost: 2200,
      sellingCostPct: 6,
      cashInvested: 95000,
      financedAmount: 240000,
      interestRatePct: 9.5,
      investorEmail: "financier@capital.com",
      autoReportCadence: "WEEKLY",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    ownerDb.collection("projectInvites").doc("OAK420").set({
      projectId: "proj_oak",
      ownerId: OWNER_UID,
      projectTitle: "Oak Street Craftsman",
      address: "412 Oak St",
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Listing projectInvites must fail (prevent scraping)
  await assertFails(contractorDb.collection("projectInvites").get());
  // Direct invite lookup succeeds
  await assertSucceeds(contractorDb.collection("projectInvites").doc("OAK420").get());

  // Scoped query succeeds for member, unfiltered query fails
  await assertSucceeds(
    ownerDb.collection("projects").where("memberUids", "array-contains", OWNER_UID).get()
  );
  await assertFails(ownerDb.collection("projects").get());

  // Outsider cannot read project before joining
  await assertFails(outsiderDb.collection("projects").doc("proj_oak").get());

  // Contractor cannot self-assign OWNER role when joining
  await assertFails(
    contractorDb.collection("projects").doc("proj_oak").update({
      memberUids: [OWNER_UID, CONTRACTOR_UID],
      memberRoles: { [OWNER_UID]: "OWNER", [CONTRACTOR_UID]: "OWNER" },
      updatedAt: pastDate(),
    })
  );

  // Contractor joins legitimately as CONTRACTOR
  await assertSucceeds(
    contractorDb.collection("projects").doc("proj_oak").update({
      memberUids: [OWNER_UID, CONTRACTOR_UID],
      memberRoles: { [OWNER_UID]: "OWNER", [CONTRACTOR_UID]: "CONTRACTOR" },
      updatedAt: pastDate(),
    })
  );

  // Investor joins legitimately as INVESTOR
  await assertSucceeds(
    investorDb.collection("projects").doc("proj_oak").update({
      memberUids: [OWNER_UID, CONTRACTOR_UID, INVESTOR_UID],
      memberRoles: {
        [OWNER_UID]: "OWNER",
        [CONTRACTOR_UID]: "CONTRACTOR",
        [INVESTOR_UID]: "INVESTOR",
      },
      updatedAt: pastDate(),
    })
  );

  // Contractor cannot mutate project purchasePrice / ownerId
  await assertFails(
    contractorDb.collection("projects").doc("proj_oak").update({
      purchasePrice: 1000,
      updatedAt: pastDate(),
    })
  );
});

test("Subcollections: daily updates, tasks, materials, photos, floorPlans & investor read-only constraints", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const contractorDb = testEnv.authenticatedContext(CONTRACTOR_UID).firestore();
  const investorDb = testEnv.authenticatedContext(INVESTOR_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const ts = pastDate(10000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("projects").doc("proj_1").set({
      ownerId: OWNER_UID,
      memberUids: [OWNER_UID, CONTRACTOR_UID, INVESTOR_UID],
      memberRoles: {
        [OWNER_UID]: "OWNER",
        [CONTRACTOR_UID]: "CONTRACTOR",
        [INVESTOR_UID]: "INVESTOR",
      },
      inviteCode: "CODE11",
      title: "Maple Flip",
      address: "99 Maple Ave",
      phase: "ROUGH_IN",
      purchasePrice: 180000,
      rehabBudget: 45000,
      arvEstimate: 300000,
      holdingMonths: 4,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // Contractor creates a daily update (Done Today + Planned Tomorrow)
  await assertSucceeds(
    contractorDb
      .collection("projects")
      .doc("proj_1")
      .collection("updates")
      .doc("upd_1")
      .set({
        projectId: "proj_1",
        authorId: CONTRACTOR_UID,
        authorName: "Sam GC",
        authorRole: "CONTRACTOR",
        memberUids: [OWNER_UID, CONTRACTOR_UID, INVESTOR_UID],
        tradeCategory: "Electrical",
        doneToday: "Rough-in wiring completed for kitchen & bath.",
        plannedTomorrow: "City electrical rough-in inspection at 9am.",
        laborCost: 1450,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Contractor creates a material item with retailer prices
  await assertSucceeds(
    contractorDb
      .collection("projects")
      .doc("proj_1")
      .collection("materials")
      .doc("mat_1")
      .set({
        projectId: "proj_1",
        authorId: CONTRACTOR_UID,
        memberUids: [OWNER_UID, CONTRACTOR_UID, INVESTOR_UID],
        name: "LifeProof Oak LVP Flooring",
        category: "Flooring",
        quantity: 1200,
        unit: "sq ft",
        status: "NEEDED",
        amazonPrice: 3.49,
        ebayPrice: 3.25,
        homeDepotPrice: 2.99,
        lowesPrice: 3.19,
        selectedRetailer: "HOME_DEPOT",
        actualUnitCost: 2.99,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Contractor creates a floor plan scan
  await assertSucceeds(
    contractorDb
      .collection("projects")
      .doc("proj_1")
      .collection("floorPlans")
      .doc("fp_1")
      .set({
        projectId: "proj_1",
        authorId: CONTRACTOR_UID,
        memberUids: [OWNER_UID, CONTRACTOR_UID, INVESTOR_UID],
        name: "Main Floor",
        ceilingHeightFt: 9,
        totalSqft: 1120,
        perimeterFt: 142,
        wallSqft: 1278,
        rooms: [{ name: "Living Room", lengthFt: 20, widthFt: 16, sqft: 320 }],
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Investor can list & read materials, updates, floorPlans
  await assertSucceeds(
    investorDb
      .collection("projects")
      .doc("proj_1")
      .collection("materials")
      .where("memberUids", "array-contains", INVESTOR_UID)
      .get()
  );
  await assertSucceeds(
    investorDb
      .collection("projects")
      .doc("proj_1")
      .collection("floorPlans")
      .where("memberUids", "array-contains", INVESTOR_UID)
      .get()
  );

  // Investor cannot create or mutate materials or tasks
  await assertFails(
    investorDb
      .collection("projects")
      .doc("proj_1")
      .collection("materials")
      .doc("mat_1")
      .update({ status: "ORDERED", updatedAt: pastDate() })
  );

  // Investor CAN post a check-in update note
  await assertSucceeds(
    investorDb
      .collection("projects")
      .doc("proj_1")
      .collection("updates")
      .doc("upd_inv")
      .set({
        projectId: "proj_1",
        authorId: INVESTOR_UID,
        authorName: "Capital Partner",
        authorRole: "INVESTOR",
        memberUids: [OWNER_UID, CONTRACTOR_UID, INVESTOR_UID],
        tradeCategory: "Finance",
        doneToday: "Approved Draw #2 for rough-in materials.",
        laborCost: 0,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Outsider cannot read subcollections or inject @DocumentId `id`
  await assertFails(
    outsiderDb
      .collection("projects")
      .doc("proj_1")
      .collection("updates")
      .doc("upd_1")
      .get()
  );
  await assertFails(
    ownerDb
      .collection("projects")
      .doc("proj_1")
      .collection("tasks")
      .doc("task_bad")
      .set({
        id: "task_bad",
        projectId: "proj_1",
        authorId: OWNER_UID,
        memberUids: [OWNER_UID, CONTRACTOR_UID, INVESTOR_UID],
        title: "Invalid ID field",
        phase: "DEMO",
        assigneeRole: "OWNER",
        status: "TODO",
        estimatedCost: 100,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Future timestamp rejected
  await assertFails(
    ownerDb
      .collection("projects")
      .doc("proj_1")
      .collection("tasks")
      .doc("task_future")
      .set({
        projectId: "proj_1",
        authorId: OWNER_UID,
        memberUids: [OWNER_UID, CONTRACTOR_UID, INVESTOR_UID],
        title: "Future timestamp",
        phase: "DEMO",
        assigneeRole: "OWNER",
        status: "TODO",
        estimatedCost: 100,
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
  );
});

test("Contractors, backend monetization toggles, finishes, and AI designs enforce role and billing boundaries", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, {
    email: "reosbpo@gmail.com",
    email_verified: true,
  }).firestore();
  const contractorDb = testEnv.authenticatedContext(CONTRACTOR_UID).firestore();
  const investorDb = testEnv.authenticatedContext(INVESTOR_UID).firestore();
  const ts = pastDate(10000);

  // Admin initializes backend monetization toggles (sign-up fee ON, monthly sub ON, require payment ON)
  await assertSucceeds(
    ownerDb.collection("appConfig").doc("monetization").set({
      adminUids: [OWNER_UID],
      signUpFeeEnabled: true,
      signUpFeeAmountUsd: 49,
      signUpFeeProductId: "fliptrack_contractor_signup_fee",
      monthlySubscriptionEnabled: true,
      monthlySubscriptionAmountUsd: 29,
      monthlySubscriptionProductId: "fliptrack_contractor_monthly",
      requirePaymentForProfilePublish: true,
      billingNotes: "Launch pricing",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Non-admin contractor cannot disable backend fees or hijack config
  await assertFails(
    contractorDb.collection("appConfig").doc("monetization").update({
      signUpFeeEnabled: false,
      monthlySubscriptionEnabled: false,
      updatedAt: pastDate(),
    })
  );

  // Contractor cannot publish while unpaid when requirePaymentForProfilePublish is ON
  await assertFails(
    contractorDb.collection("contractors").doc(CONTRACTOR_UID).set({
      userId: CONTRACTOR_UID,
      businessName: "Summit Remodel LLC",
      contactName: "Sam Contractor",
      serviceArea: "Austin, TX",
      yearsExperience: 10,
      skills: ["General Contracting", "Kitchens"],
      licenses: [{ licenseType: "GC", licenseNumber: "TX-88412", state: "TX" }],
      published: true,
      billingPlanSelected: "SIGNUP_PLUS_MONTHLY",
      signUpFeePaid: false,
      subscriptionActive: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Contractor CAN save draft unpaid profile (published: false)
  await assertSucceeds(
    contractorDb.collection("contractors").doc(CONTRACTOR_UID).set({
      userId: CONTRACTOR_UID,
      businessName: "Summit Remodel LLC",
      contactName: "Sam Contractor",
      serviceArea: "Austin, TX",
      yearsExperience: 10,
      skills: ["General Contracting", "Kitchens"],
      licenses: [{ licenseType: "GC", licenseNumber: "TX-88412", state: "TX" }],
      published: false,
      billingPlanSelected: "SIGNUP_PLUS_MONTHLY",
      signUpFeePaid: false,
      subscriptionActive: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Contractor cannot forge paid status without a Play purchase ref
  await assertFails(
    contractorDb.collection("contractors").doc(CONTRACTOR_UID).update({
      signUpFeePaid: true,
      subscriptionActive: true,
      published: true,
      updatedAt: pastDate(),
    })
  );

  // Admin turns fees OFF via backend toggle -> contractor can now publish for free
  await assertSucceeds(
    ownerDb.collection("appConfig").doc("monetization").update({
      signUpFeeEnabled: false,
      monthlySubscriptionEnabled: false,
      updatedAt: pastDate(),
    })
  );

  await assertSucceeds(
    contractorDb.collection("contractors").doc(CONTRACTOR_UID).update({
      published: true,
      updatedAt: pastDate(),
    })
  );

  // Authenticated project users can query published contractors
  await assertSucceeds(
    ownerDb.collection("contractors").where("published", "==", true).get()
  );

  // Finishes & AI Designs inside a shared project
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("projects").doc("proj_ai").set({
      ownerId: OWNER_UID,
      memberUids: [OWNER_UID, CONTRACTOR_UID, INVESTOR_UID],
      memberRoles: {
        [OWNER_UID]: "OWNER",
        [CONTRACTOR_UID]: "CONTRACTOR",
        [INVESTOR_UID]: "INVESTOR",
      },
      inviteCode: "CODE22",
      title: "Cedar Flip",
      address: "22 Cedar Ln",
      phase: "FINISHES",
      purchasePrice: 200000,
      rehabBudget: 60000,
      arvEstimate: 350000,
      holdingMonths: 4,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  await assertSucceeds(
    contractorDb.collection("projects").doc("proj_ai").collection("finishes").doc("fin_1").set({
      projectId: "proj_ai",
      authorId: CONTRACTOR_UID,
      memberUids: [OWNER_UID, CONTRACTOR_UID, INVESTOR_UID],
      category: "PAINT",
      room: "Living Room",
      brand: "Sherwin-Williams",
      productName: "Alabaster",
      colorCode: "SW 7008",
      hexColor: "#EDEAE0",
      sheenOrFinish: "Eggshell",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    ownerDb.collection("projects").doc("proj_ai").collection("aiDesigns").doc("ai_1").set({
      projectId: "proj_ai",
      authorId: OWNER_UID,
      authorName: "Alex Owner",
      memberUids: [OWNER_UID, CONTRACTOR_UID, INVESTOR_UID],
      designType: "LISTING_COPY",
      title: "MLS Listing Draft",
      promptUsed: "Generate bright modern listing copy from completed kitchen and paint.",
      generatedText: "Fully reimagined 3BR craftsman with quartz island and SW Alabaster finishes.",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Investor can read finishes & AI designs, but cannot create or mutate them
  await assertSucceeds(
    investorDb.collection("projects").doc("proj_ai").collection("finishes")
      .where("memberUids", "array-contains", INVESTOR_UID).get()
  );
  await assertFails(
    investorDb.collection("projects").doc("proj_ai").collection("aiDesigns").doc("ai_bad").set({
      projectId: "proj_ai",
      authorId: INVESTOR_UID,
      authorName: "Investor",
      memberUids: [OWNER_UID, CONTRACTOR_UID, INVESTOR_UID],
      designType: "LISTING_COPY",
      title: "Unauthorized",
      promptUsed: "Test",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Commercial / Hospitality Hotel project creation succeeds, invalid sector fails
  await assertSucceeds(
    ownerDb.collection("projects").doc("proj_hotel").set({
      ownerId: OWNER_UID,
      memberUids: [OWNER_UID],
      memberRoles: { [OWNER_UID]: "OWNER" },
      inviteCode: "HOTEL88",
      title: "Harborview Boutique Hotel",
      address: "500 Bayfront Blvd",
      propertySector: "COMMERCIAL",
      projectScale: "HOSPITALITY_HOTEL",
      unitCount: 48,
      phase: "ROUGH_IN",
      purchasePrice: 4200000,
      rehabBudget: 1200000,
      arvEstimate: 7100000,
      holdingMonths: 14,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    ownerDb.collection("projects").doc("proj_bad_sector").set({
      ownerId: OWNER_UID,
      memberUids: [OWNER_UID],
      memberRoles: { [OWNER_UID]: "OWNER" },
      inviteCode: "BADSEC",
      title: "Bad Sector",
      address: "100 Main St",
      propertySector: "INDUSTRIAL_INVALID",
      projectScale: "HOSPITALITY_HOTEL",
      unitCount: 10,
      phase: "ACQUISITION",
      purchasePrice: 100000,
      rehabBudget: 20000,
      arvEstimate: 160000,
      holdingMonths: 3,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Estimates, accounting expenses, partner memberships, and managed flip requests enforce rules", async () => {
  const adminDb = testEnv.authenticatedContext(OWNER_UID, {
    email: "reosbpo@gmail.com",
    email_verified: true,
  }).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID).firestore();
  const contractorDb = testEnv.authenticatedContext(CONTRACTOR_UID).firestore();
  const investorDb = testEnv.authenticatedContext(INVESTOR_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const ts = pastDate(10000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("projects").doc("proj_est").set({
      ownerId: OWNER_UID,
      memberUids: [OWNER_UID, CONTRACTOR_UID, INVESTOR_UID],
      memberRoles: {
        [OWNER_UID]: "OWNER",
        [CONTRACTOR_UID]: "CONTRACTOR",
        [INVESTOR_UID]: "INVESTOR",
      },
      inviteCode: "EST777",
      title: "Austin Craftsman",
      address: "777 Congress Ave",
      cityStateZip: "Austin, TX",
      propertySector: "RESIDENTIAL",
      projectScale: "WHOLE_HOME",
      unitCount: 1,
      phase: "ACQUISITION",
      purchasePrice: 310000,
      rehabBudget: 75000,
      arvEstimate: 495000,
      holdingMonths: 5,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // Owner creates a location + DIY/Pro project estimate
  await assertSucceeds(
    ownerDb.collection("projects").doc("proj_est").collection("estimates").doc("est_1").set({
      projectId: "proj_est",
      authorId: OWNER_UID,
      memberUids: [OWNER_UID, CONTRACTOR_UID, INVESTOR_UID],
      title: "Austin Kitchen & Bath Scope",
      locationQuery: "Austin, TX",
      regionMultiplier: 1.05,
      propertySector: "RESIDENTIAL",
      projectScale: "WHOLE_HOME",
      sqft: 1850,
      conditionTier: "STANDARD_FLIP",
      aiObservedSummary: "Dated oak cabinets and worn carpet observed.",
      items: [
        {
          id: "paint",
          category: "Paint",
          title: "Interior Wall Paint",
          materialCost: 1100,
          proLaborCost: 2400,
          diyDifficulty: "Easy DIY",
          useDiy: true,
        },
      ],
      totalMaterialCost: 1100,
      totalProLaborCost: 2400,
      totalSelectedCost: 1100,
      estimatedWeeks: 6,
      estimatedArvUplift: 42000,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Investor can read estimates and expenses, cannot mutate them
  await assertSucceeds(
    investorDb.collection("projects").doc("proj_est").collection("estimates")
      .where("memberUids", "array-contains", INVESTOR_UID).get()
  );
  await assertFails(
    investorDb.collection("projects").doc("proj_est").collection("expenses").doc("exp_bad").set({
      projectId: "proj_est",
      authorId: INVESTOR_UID,
      memberUids: [OWNER_UID, CONTRACTOR_UID, INVESTOR_UID],
      title: "Unauthorized Expense",
      category: "MATERIALS",
      amount: 500,
      dateLabel: "2026-12-06",
      taxDeductible: true,
      paid: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Contractor creates an accounting expense
  await assertSucceeds(
    contractorDb.collection("projects").doc("proj_est").collection("expenses").doc("exp_1").set({
      projectId: "proj_est",
      authorId: CONTRACTOR_UID,
      memberUids: [OWNER_UID, CONTRACTOR_UID, INVESTOR_UID],
      title: "Quartz Slab Deposit",
      vendor: "Stone Gallery Austin",
      category: "MATERIALS",
      amount: 2450,
      dateLabel: "Dec 6, 2026",
      paymentMethod: "Business Card",
      taxDeductible: true,
      paid: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    outsiderDb.collection("projects").doc("proj_est").collection("expenses").doc("exp_1").get()
  );

  // Partner Membership: cannot forge paid tier without Play token, CAN create FREE_PREVIEW
  await assertFails(
    contractorDb.collection("partnerMemberships").doc(CONTRACTOR_UID).set({
      userId: CONTRACTOR_UID,
      tier: "COPILOT_PARTNER",
      referralCode: "PARTNER456",
      completedJourneySteps: [],
      completedLessonIds: [],
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    contractorDb.collection("partnerMemberships").doc(CONTRACTOR_UID).set({
      userId: CONTRACTOR_UID,
      tier: "FREE_PREVIEW",
      referralCode: "PARTNER456",
      referredByCode: "REFOWNER1",
      completedJourneySteps: ["STEP_1_DEAL"],
      completedLessonIds: ["lesson_1"],
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Managed "We Take the Wheel" Request: user can submit with retainerPaid=false, cannot forge retainerPaid=true without token
  await assertFails(
    contractorDb.collection("managedRequests").doc("req_forged").set({
      userId: CONTRACTOR_UID,
      userName: "Sam Investor",
      projectId: "proj_est",
      projectTitle: "Austin Craftsman",
      rehabBudget: 75000,
      estimatedMgmtFeeUsd: 7500,
      setupRetainerUsd: 950,
      feeModel: "PERCENT_REHAB_10",
      retainerPaid: true,
      status: "SUBMITTED",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    contractorDb.collection("managedRequests").doc("req_valid").set({
      userId: CONTRACTOR_UID,
      userName: "Sam Investor",
      projectId: "proj_est",
      projectTitle: "Austin Craftsman",
      propertyAddress: "777 Congress Ave",
      location: "Austin, TX",
      rehabBudget: 75000,
      estimatedMgmtFeeUsd: 7500,
      setupRetainerUsd: 950,
      feeModel: "PERCENT_REHAB_10",
      partnershipCode: "PARTNER1",
      contactEmail: "sam@example.com",
      retainerPaid: false,
      status: "SUBMITTED",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  // Outsider cannot read contractor's managed request; admin can read & update status
  await assertFails(outsiderDb.collection("managedRequests").doc("req_valid").get());
  await assertSucceeds(
    adminDb.collection("managedRequests").doc("req_valid").update({
      status: "ACTIVE_MANAGED",
      updatedAt: pastDate(),
    })
  );

  // Extended monetization config admin controls
  await assertSucceeds(
    adminDb.collection("appConfig").doc("monetization").set({
      adminUids: [OWNER_UID],
      signUpFeeEnabled: false,
      signUpFeeAmountUsd: 49,
      signUpFeeProductId: "fliptrack_contractor_signup_fee",
      monthlySubscriptionEnabled: false,
      monthlySubscriptionAmountUsd: 29,
      monthlySubscriptionProductId: "fliptrack_contractor_monthly",
      requirePaymentForProfilePublish: true,
      investorStarterEnabled: true,
      investorStarterMonthlyUsd: 49,
      investorStarterProductId: "fliptrack_investor_starter_monthly",
      partnerCopilotEnabled: true,
      partnerCopilotMonthlyUsd: 149,
      partnerCopilotProductId: "fliptrack_partner_copilot_monthly",
      managedPartnershipEnabled: true,
      managedSetupRetainerUsd: 950,
      managedRetainerProductId: "fliptrack_managed_retainer",
      managedFeePercentOfRehab: 10,
      managedMonthlyOversightUsd: 495,
      managedProfitSplitPct: 20,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("7. Contractor CRM customers, client estimates -> invoice conversion, and payment handles", async () => {
  const contractorDb = testEnv.authenticatedContext(CONTRACTOR_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const ts = pastDate(10000);

  // Contractor saves profile with Cash App, Venmo, PayPal.me, Zelle handles
  await assertSucceeds(
    contractorDb.collection("contractors").doc(CONTRACTOR_UID).set({
      userId: CONTRACTOR_UID,
      businessName: "Summit Build & Tile LLC",
      contactName: "Sam Vance",
      serviceArea: "Austin, TX",
      yearsExperience: 12,
      skills: ["Kitchen Remodel", "Bath & Tile"],
      licenses: [{ licenseType: "GC", licenseNumber: "TX-88421", state: "TX", expires: "2028", insuredAmount: "$2M" }],
      published: false,
      billingPlanSelected: "FREE_TIER",
      signUpFeePaid: false,
      subscriptionActive: false,
      cashAppTag: "$SummitBuildTX",
      venmoHandle: "@SummitBuildTX",
      paypalMeHandle: "summitbuildtx",
      zelleContact: "pay@summitbuild.com",
      acceptedPaymentMethods: ["Cash App", "Venmo", "PayPal", "Zelle"],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Contractor creates a customer contact record
  const custRef = contractorDb.collection("contractors").doc(CONTRACTOR_UID).collection("customers").doc("cust_1");
  await assertSucceeds(
    custRef.set({
      contractorUid: CONTRACTOR_UID,
      fullName: "Elena Morales",
      companyName: "Morales Boutique Suites",
      phone: "512-555-0192",
      email: "elena@morales.example.com",
      propertyAddress: "1408 S Lamar Blvd",
      cityStateZip: "Austin, TX 78704",
      projectSector: "COMMERCIAL",
      notes: "Boutique lobby & bath tile refresh",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Outsider cannot read or write contractor's customer directory
  await assertFails(outsiderDb.collection("contractors").doc(CONTRACTOR_UID).collection("customers").doc("cust_1").get());
  await assertFails(
    outsiderDb.collection("contractors").doc(CONTRACTOR_UID).collection("customers").doc("cust_bad").set({
      contractorUid: OUTSIDER_UID,
      fullName: "Spoofed Client",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Contractor creates an itemized client estimate
  const estRef = contractorDb.collection("contractors").doc(CONTRACTOR_UID).collection("estimates").doc("cest_1");
  await assertSucceeds(
    estRef.set({
      contractorUid: CONTRACTOR_UID,
      customerId: "cust_1",
      customerName: "Elena Morales",
      customerPhone: "512-555-0192",
      customerEmail: "elena@morales.example.com",
      propertyAddress: "1408 S Lamar Blvd, Austin, TX 78704",
      title: "Lobby Porcelain Tile & Vanity Install",
      propertySector: "COMMERCIAL",
      items: [
        { id: "1", category: "Materials", description: "Porcelain Slab Tile", quantity: 400, unit: "sq ft", unitPrice: 6.5, isLabor: false },
        { id: "2", category: "Labor", description: "Tile Demo & Thinset Install", quantity: 1, unit: "job", unitPrice: 3200, isLabor: true },
      ],
      subtotal: 5800,
      taxPct: 8.25,
      taxAmount: 478.5,
      discountUsd: 100,
      totalAmount: 6178.5,
      validUntilLabel: "30 days",
      notes: "50% deposit on approval",
      status: "APPROVED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Contractor converts estimate into an invoice with Cash App / Venmo / PayPal links
  const invRef = contractorDb.collection("contractors").doc(CONTRACTOR_UID).collection("invoices").doc("cinv_1");
  await assertSucceeds(
    invRef.set({
      contractorUid: CONTRACTOR_UID,
      invoiceNumber: "INV-2026-1001",
      sourceEstimateId: "cest_1",
      customerId: "cust_1",
      customerName: "Elena Morales",
      customerPhone: "512-555-0192",
      customerEmail: "elena@morales.example.com",
      propertyAddress: "1408 S Lamar Blvd, Austin, TX 78704",
      title: "Lobby Porcelain Tile & Vanity Install",
      propertySector: "COMMERCIAL",
      items: [
        { id: "1", category: "Materials", description: "Porcelain Slab Tile", quantity: 400, unit: "sq ft", unitPrice: 6.5, isLabor: false },
        { id: "2", category: "Labor", description: "Tile Demo & Thinset Install", quantity: 1, unit: "job", unitPrice: 3200, isLabor: true },
      ],
      subtotal: 5800,
      taxPct: 8.25,
      taxAmount: 478.5,
      discountUsd: 100,
      totalAmount: 6178.5,
      amountPaid: 0,
      balanceDue: 6178.5,
      dueDateLabel: "Due Upon Receipt",
      status: "UNPAID",
      cashAppTag: "$SummitBuildTX",
      venmoHandle: "@SummitBuildTX",
      paypalMeHandle: "summitbuildtx",
      zelleContact: "pay@summitbuild.com",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    estRef.update({
      status: "CONVERTED",
      convertedInvoiceId: "cinv_1",
      updatedAt: pastDate(),
    })
  );

  // Contractor records payment on invoice; outsider cannot read invoice
  await assertSucceeds(
    invRef.update({
      amountPaid: 3000,
      balanceDue: 3178.5,
      status: "PARTIAL",
      updatedAt: pastDate(),
    })
  );
  await assertFails(outsiderDb.collection("contractors").doc(CONTRACTOR_UID).collection("invoices").doc("cinv_1").get());
});



