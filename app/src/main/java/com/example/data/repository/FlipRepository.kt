package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AccountingExpense
import com.example.data.model.AiDesignResult
import com.example.data.model.AiDesignType
import com.example.data.model.AutoReportCadence
import com.example.data.model.BillingPlanOption
import com.example.data.model.AdminKickbackRecord
import com.example.data.model.ConditionTier
import com.example.data.model.ContractorCustomer
import com.example.data.model.ContractorEstimate
import com.example.data.model.ContractorEstimateStatus
import com.example.data.model.ContractorGig
import com.example.data.model.ContractorInvoice
import com.example.data.model.ContractorLicense
import com.example.data.model.ContractorLineItem
import com.example.data.model.ContractorProfile
import com.example.data.model.DailyUpdate
import com.example.data.model.EstimateLineItem
import com.example.data.model.ExpenseCategory
import com.example.data.model.FinishCategory
import com.example.data.model.FinishSpec
import com.example.data.model.FlipPhase
import com.example.data.model.FlipProject
import com.example.data.model.FlipTask
import com.example.data.model.FloorPlanRoom
import com.example.data.model.FloorPlanScan
import com.example.data.model.InvoiceStatus
import com.example.data.model.ManagedFeeModel
import com.example.data.model.ManagedProjectRequest
import com.example.data.model.MaterialItem
import com.example.data.model.MaterialStatus
import com.example.data.model.MonetizationConfig
import com.example.data.model.PartnerMembership
import com.example.data.model.PartnerTier
import com.example.data.model.PhotoTag
import com.example.data.model.ProjectEstimate
import com.example.data.model.ProjectInvite
import com.example.data.model.ProjectPhoto
import com.example.data.model.ProjectScale
import com.example.data.model.PropertySector
import com.example.data.model.Retailer
import com.example.data.model.RetailerAccountLink
import com.example.data.model.TaskStatus
import com.example.data.model.TeamRole
import com.example.data.model.UserProfile
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

class FlipRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun <T> Flow<T>.logFirestoreErrors(uid: String, operation: OperationType, path: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(exceptionToLog, operation, path)
            }
            throw error
        }

    // --- User Profile ---
    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user profile observation." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    suspend fun upsertUserProfile(displayName: String, email: String, preferredRole: TeamRole): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val cleanName = displayName.trim().ifBlank { "Project Buddy Member" }.take(80)
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to cleanName,
                    "preferredRole" to preferredRole.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (email.isNotBlank()) updates["email"] = email.trim().take(120)
                docRef.update(updates).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "email" to email.trim().take(120),
                    "preferredRole" to preferredRole.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Projects ---
    fun observeProjects(userId: String): Flow<List<FlipProject>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Refusing cross-user project query." }
        val path = "projects"
        emitAll(
            db.collection("projects")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FlipProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun createProject(
        title: String,
        address: String,
        cityStateZip: String,
        propertySector: PropertySector = PropertySector.RESIDENTIAL,
        projectScale: ProjectScale = ProjectScale.WHOLE_HOME,
        unitCount: Long = 1L,
        phase: FlipPhase,
        mlsNumber: String,
        mlsSource: String,
        listPrice: Double,
        sqft: Long,
        beds: Double,
        baths: Double,
        yearBuilt: Long,
        lotSqft: Long,
        daysOnMarket: Long,
        purchasePrice: Double,
        closingCosts: Double,
        rehabBudget: Double,
        arvEstimate: Double,
        holdingMonths: Long,
        monthlyHoldingCost: Double,
        sellingCostPct: Double,
        cashInvested: Double,
        financedAmount: Double,
        interestRatePct: Double,
        investorEmail: String,
        autoReportCadence: AutoReportCadence,
        notes: String
    ): Result<String> {
        var path = "projects"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            val cleanAddr = address.trim().take(200)
            require(cleanTitle.isNotBlank()) { "Project title is required." }
            require(cleanAddr.isNotBlank()) { "Property address is required." }

            val projRef = db.collection("projects").document()
            path = projRef.path
            val inviteCode = generateInviteCode()

            val projectPayload = mapOf(
                "ownerId" to uid,
                "memberUids" to listOf(uid),
                "memberRoles" to mapOf(uid to TeamRole.OWNER.name),
                "inviteCode" to inviteCode,
                "title" to cleanTitle,
                "address" to cleanAddr,
                "cityStateZip" to cityStateZip.trim().take(120),
                "propertySector" to propertySector.name,
                "projectScale" to projectScale.name,
                "unitCount" to unitCount.coerceIn(1L, 10_000L),
                "phase" to phase.name,
                "mlsNumber" to mlsNumber.trim().take(40),
                "mlsSource" to mlsSource.trim().take(60),
                "listPrice" to listPrice.coerceAtLeast(0.0),
                "sqft" to sqft.coerceIn(0L, 1_000_000L),
                "beds" to beds.coerceIn(0.0, 100.0),
                "baths" to baths.coerceIn(0.0, 100.0),
                "yearBuilt" to yearBuilt.coerceIn(0L, 2100L),
                "lotSqft" to lotSqft.coerceIn(0L, 50_000_000L),
                "daysOnMarket" to daysOnMarket.coerceIn(0L, 10_000L),
                "purchasePrice" to purchasePrice.coerceAtLeast(0.0),
                "closingCosts" to closingCosts.coerceAtLeast(0.0),
                "rehabBudget" to rehabBudget.coerceAtLeast(0.0),
                "arvEstimate" to arvEstimate.coerceAtLeast(0.0),
                "holdingMonths" to holdingMonths.coerceIn(1L, 120L),
                "monthlyHoldingCost" to monthlyHoldingCost.coerceAtLeast(0.0),
                "sellingCostPct" to sellingCostPct.coerceIn(0.0, 25.0),
                "cashInvested" to cashInvested.coerceAtLeast(0.0),
                "financedAmount" to financedAmount.coerceAtLeast(0.0),
                "interestRatePct" to interestRatePct.coerceIn(0.0, 30.0),
                "investorEmail" to investorEmail.trim().take(120),
                "autoReportCadence" to autoReportCadence.name,
                "notes" to notes.trim().take(1000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val invitePayload = mapOf(
                "projectId" to projRef.id,
                "ownerId" to uid,
                "projectTitle" to cleanTitle,
                "address" to cleanAddr,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(projRef, projectPayload)
            batch.set(db.collection("projectInvites").document(inviteCode), invitePayload)
            batch.commit().await()

            Result.success(projRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProjectDetails(projectId: String, updates: Map<String, Any>): Result<Unit> {
        val path = "projects/$projectId"
        return try {
            requireUserId()
            require(projectId.isNotBlank()) { "Project ID is required." }
            val payload = updates.toMutableMap().apply {
                remove("id")
                remove("ownerId")
                remove("inviteCode")
                remove("createdAt")
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("projects").document(projectId).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinProjectByCode(inviteCode: String, role: TeamRole): Result<String> {
        val cleanCode = inviteCode.trim().uppercase().replace(Regex("[^A-Z0-9_-]"), "")
        var path = "projectInvites/$cleanCode"
        return try {
            val uid = requireUserId()
            require(cleanCode.length in 4..16) { "Enter a valid 4–16 character project invite code." }
            require(role != TeamRole.OWNER) { "Select Partner, Contractor, Subcontractor, or Investor." }

            val inviteSnap = db.collection("projectInvites").document(cleanCode).get().await()
            val invite = inviteSnap.toObject(ProjectInvite::class.java)
                ?: error("Invite code '$cleanCode' was not found.")
            check(invite.active) { "This invite code has been deactivated." }

            val projectId = invite.projectId
            path = "projects/$projectId"
            db.collection("projects").document(projectId).update(
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "memberRoles.$uid" to role.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(projectId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * When new team members join a project, ensures existing subcollection documents
     * carry the up-to-date memberUids list so scoped queries succeed for everyone.
     */
    suspend fun syncMemberUidsToSubcollections(project: FlipProject): Result<Unit> {
        val path = "projects/${project.id}"
        return try {
            val uid = requireUserId()
            if (uid !in project.memberUids) return Result.success(Unit)
            val targetMembers = project.memberUids
            val subCollections = listOf(
                "updates", "tasks", "materials", "photos", "floorPlans",
                "finishes", "aiDesigns", "estimates", "expenses"
            )

            for (sub in subCollections) {
                val snap = db.collection("projects").document(project.id)
                    .collection(sub)
                    .whereArrayContains("memberUids", uid)
                    .get()
                    .await()
                val batch = db.batch()
                var hasWrites = false
                for (doc in snap.documents) {
                    val existingMembers = (doc.get("memberUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                    if (!existingMembers.containsAll(targetMembers)) {
                        batch.update(
                            doc.reference,
                            mapOf(
                                "memberUids" to targetMembers,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        hasWrites = true
                    }
                }
                if (hasWrites) batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Subcollection Streams ---
    fun observeUpdates(projectId: String, userId: String): Flow<List<DailyUpdate>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "projects/$projectId/updates"
        emitAll(
            db.collection("projects").document(projectId).collection("updates")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DailyUpdate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeTasks(projectId: String, userId: String): Flow<List<FlipTask>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "projects/$projectId/tasks"
        emitAll(
            db.collection("projects").document(projectId).collection("tasks")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FlipTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeMaterials(projectId: String, userId: String): Flow<List<MaterialItem>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "projects/$projectId/materials"
        emitAll(
            db.collection("projects").document(projectId).collection("materials")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(MaterialItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observePhotos(projectId: String, userId: String): Flow<List<ProjectPhoto>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "projects/$projectId/photos"
        emitAll(
            db.collection("projects").document(projectId).collection("photos")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ProjectPhoto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeFloorPlans(projectId: String, userId: String): Flow<List<FloorPlanScan>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "projects/$projectId/floorPlans"
        emitAll(
            db.collection("projects").document(projectId).collection("floorPlans")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FloorPlanScan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    // --- Subcollection Mutations ---
    suspend fun addDailyUpdate(
        project: FlipProject,
        authorName: String,
        authorRole: TeamRole,
        tradeCategory: String,
        doneToday: String,
        plannedTomorrow: String,
        blocker: String,
        laborCost: Double,
        photoBase64: String?
    ): Result<Unit> {
        val path = "projects/${project.id}/updates"
        return try {
            val uid = requireUserId()
            val cleanDone = doneToday.trim().take(1000)
            require(cleanDone.isNotBlank()) { "Please describe what was completed today." }

            val payload = mutableMapOf<String, Any?>(
                "projectId" to project.id,
                "authorId" to uid,
                "authorName" to authorName.trim().ifBlank { "Team Member" }.take(80),
                "authorRole" to authorRole.name,
                "memberUids" to project.memberUids,
                "tradeCategory" to tradeCategory.trim().ifBlank { "General" }.take(60),
                "doneToday" to cleanDone,
                "plannedTomorrow" to plannedTomorrow.trim().take(1000).ifBlank { null },
                "blocker" to blocker.trim().take(500).ifBlank { null },
                "photoBase64" to photoBase64?.takeIf { it.isNotBlank() && it.length <= 350_000 },
                "laborCost" to laborCost.coerceAtLeast(0.0),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            db.collection("projects").document(project.id)
                .collection("updates").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addTask(
        project: FlipProject,
        title: String,
        phase: FlipPhase,
        assigneeName: String,
        assigneeRole: TeamRole,
        status: TaskStatus,
        dueLabel: String,
        estimatedCost: Double
    ): Result<Unit> {
        val path = "projects/${project.id}/tasks"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(140)
            require(cleanTitle.isNotBlank()) { "Task title cannot be empty." }

            val payload = mutableMapOf<String, Any?>(
                "projectId" to project.id,
                "authorId" to uid,
                "memberUids" to project.memberUids,
                "title" to cleanTitle,
                "phase" to phase.name,
                "assigneeName" to assigneeName.trim().take(80).ifBlank { null },
                "assigneeRole" to assigneeRole.name,
                "status" to status.name,
                "dueLabel" to dueLabel.trim().take(60).ifBlank { null },
                "estimatedCost" to estimatedCost.coerceAtLeast(0.0),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            db.collection("projects").document(project.id)
                .collection("tasks").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTaskStatus(projectId: String, taskId: String, status: TaskStatus): Result<Unit> {
        val path = "projects/$projectId/tasks/$taskId"
        return try {
            requireUserId()
            db.collection("projects").document(projectId)
                .collection("tasks").document(taskId)
                .update(
                    mapOf(
                        "status" to status.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addMaterialItem(
        project: FlipProject,
        name: String,
        category: String,
        quantity: Double,
        unit: String,
        amazonPrice: Double,
        ebayPrice: Double,
        homeDepotPrice: Double,
        lowesPrice: Double,
        selectedRetailer: Retailer,
        actualUnitCost: Double,
        notes: String
    ): Result<Unit> {
        val path = "projects/${project.id}/materials"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(140)
            require(cleanName.isNotBlank()) { "Material name is required." }
            require(quantity > 0.0) { "Quantity must be greater than zero." }

            val payload = mutableMapOf<String, Any?>(
                "projectId" to project.id,
                "authorId" to uid,
                "memberUids" to project.memberUids,
                "name" to cleanName,
                "category" to category.trim().ifBlank { "General" }.take(60),
                "quantity" to quantity,
                "unit" to unit.trim().ifBlank { "each" }.take(30),
                "status" to MaterialStatus.NEEDED.name,
                "amazonPrice" to amazonPrice.coerceAtLeast(0.0),
                "ebayPrice" to ebayPrice.coerceAtLeast(0.0),
                "homeDepotPrice" to homeDepotPrice.coerceAtLeast(0.0),
                "lowesPrice" to lowesPrice.coerceAtLeast(0.0),
                "selectedRetailer" to selectedRetailer.name,
                "actualUnitCost" to actualUnitCost.coerceAtLeast(0.0),
                "notes" to notes.trim().take(400).ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            db.collection("projects").document(project.id)
                .collection("materials").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMaterial(
        projectId: String,
        materialId: String,
        status: MaterialStatus? = null,
        selectedRetailer: Retailer? = null,
        amazonPrice: Double? = null,
        ebayPrice: Double? = null,
        homeDepotPrice: Double? = null,
        lowesPrice: Double? = null,
        actualUnitCost: Double? = null
    ): Result<Unit> {
        val path = "projects/$projectId/materials/$materialId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            status?.let { updates["status"] = it.name }
            selectedRetailer?.let { updates["selectedRetailer"] = it.name }
            amazonPrice?.let { updates["amazonPrice"] = it.coerceAtLeast(0.0) }
            ebayPrice?.let { updates["ebayPrice"] = it.coerceAtLeast(0.0) }
            homeDepotPrice?.let { updates["homeDepotPrice"] = it.coerceAtLeast(0.0) }
            lowesPrice?.let { updates["lowesPrice"] = it.coerceAtLeast(0.0) }
            actualUnitCost?.let { updates["actualUnitCost"] = it.coerceAtLeast(0.0) }

            db.collection("projects").document(projectId)
                .collection("materials").document(materialId)
                .update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addProjectPhoto(
        project: FlipProject,
        authorName: String,
        caption: String,
        phase: FlipPhase,
        tag: PhotoTag,
        imageBase64: String
    ): Result<Unit> {
        val path = "projects/${project.id}/photos"
        return try {
            val uid = requireUserId()
            require(imageBase64.length in 10..350_000) { "Photo size must be under 350 KB after compression." }

            val payload = mutableMapOf<String, Any?>(
                "projectId" to project.id,
                "authorId" to uid,
                "authorName" to authorName.trim().ifBlank { "Team Member" }.take(80),
                "memberUids" to project.memberUids,
                "caption" to caption.trim().take(240).ifBlank { null },
                "phase" to phase.name,
                "tag" to tag.name,
                "imageBase64" to imageBase64,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            db.collection("projects").document(project.id)
                .collection("photos").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveFloorPlanScan(
        project: FlipProject,
        name: String,
        ceilingHeightFt: Double,
        rooms: List<FloorPlanRoom>,
        blueprintBase64: String?
    ): Result<Unit> {
        val path = "projects/${project.id}/floorPlans"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().ifBlank { "Main Level" }.take(100)
            val totalSqft = rooms.sumOf { it.sqft }
            val perimeterFt = rooms.sumOf { 2.0 * (it.lengthFt + it.widthFt) }
            val wallSqft = perimeterFt * ceilingHeightFt.coerceIn(6.0, 30.0)

            val roomMaps = rooms.take(30).map { r ->
                mapOf(
                    "name" to r.name.take(60),
                    "roomType" to r.roomType.take(40),
                    "lengthFt" to r.lengthFt,
                    "widthFt" to r.widthFt,
                    "sqft" to r.sqft
                )
            }

            val payload = mutableMapOf<String, Any?>(
                "projectId" to project.id,
                "authorId" to uid,
                "memberUids" to project.memberUids,
                "name" to cleanName,
                "ceilingHeightFt" to ceilingHeightFt.coerceIn(6.0, 30.0),
                "totalSqft" to totalSqft,
                "perimeterFt" to perimeterFt,
                "wallSqft" to wallSqft,
                "rooms" to roomMaps,
                "blueprintBase64" to blueprintBase64?.takeIf { it.isNotBlank() && it.length <= 350_000 },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            db.collection("projects").document(project.id)
                .collection("floorPlans").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Finishes & Paint Colors ---
    fun observeFinishes(projectId: String, userId: String): Flow<List<FinishSpec>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "projects/$projectId/finishes"
        emitAll(
            db.collection("projects").document(projectId).collection("finishes")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FinishSpec::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { "${it.room}_${it.category}" }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun addFinishSpec(
        project: FlipProject,
        category: FinishCategory,
        room: String,
        brand: String,
        productName: String,
        colorCode: String,
        hexColor: String,
        sheenOrFinish: String,
        notes: String
    ): Result<Unit> {
        val path = "projects/${project.id}/finishes"
        return try {
            val uid = requireUserId()
            val cleanRoom = room.trim().take(80)
            val cleanBrand = brand.trim().take(80)
            val cleanProduct = productName.trim().take(120)
            require(cleanRoom.isNotBlank()) { "Room or area is required." }
            require(cleanBrand.isNotBlank()) { "Brand is required." }
            require(cleanProduct.isNotBlank()) { "Color or product name is required." }

            val payload = mutableMapOf<String, Any?>(
                "projectId" to project.id,
                "authorId" to uid,
                "memberUids" to project.memberUids,
                "category" to category.name,
                "room" to cleanRoom,
                "brand" to cleanBrand,
                "productName" to cleanProduct,
                "colorCode" to colorCode.trim().take(60).ifBlank { null },
                "hexColor" to hexColor.trim().take(16).ifBlank { null },
                "sheenOrFinish" to sheenOrFinish.trim().take(60).ifBlank { null },
                "notes" to notes.trim().take(500).ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            db.collection("projects").document(project.id)
                .collection("finishes").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteFinishSpec(projectId: String, finishId: String): Result<Unit> {
        val path = "projects/$projectId/finishes/$finishId"
        return try {
            requireUserId()
            db.collection("projects").document(projectId)
                .collection("finishes").document(finishId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- AI Designs & Listing Write-Ups ---
    fun observeAiDesigns(projectId: String, userId: String): Flow<List<AiDesignResult>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "projects/$projectId/aiDesigns"
        emitAll(
            db.collection("projects").document(projectId).collection("aiDesigns")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AiDesignResult::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun saveAiDesignResult(
        project: FlipProject,
        authorName: String,
        designType: AiDesignType,
        title: String,
        promptUsed: String,
        generatedText: String?,
        inputImageBase64: String?,
        outputImageBase64: String?
    ): Result<Unit> {
        val path = "projects/${project.id}/aiDesigns"
        return try {
            val uid = requireUserId()
            val payload = mutableMapOf<String, Any?>(
                "projectId" to project.id,
                "authorId" to uid,
                "authorName" to authorName.trim().ifBlank { "Project Buddy Team" }.take(80),
                "memberUids" to project.memberUids,
                "designType" to designType.name,
                "title" to title.trim().ifBlank { designType.label }.take(140),
                "promptUsed" to promptUsed.trim().ifBlank { designType.label }.take(1500),
                "generatedText" to generatedText?.trim()?.take(8000)?.ifBlank { null },
                "inputImageBase64" to inputImageBase64?.takeIf { it.isNotBlank() && it.length <= 350_000 },
                "outputImageBase64" to outputImageBase64?.takeIf { it.isNotBlank() && it.length <= 350_000 },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            db.collection("projects").document(project.id)
                .collection("aiDesigns").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Backend Monetization Controls (/appConfig/monetization) ---
    fun observeMonetizationConfig(): Flow<MonetizationConfig?> = flow {
        val uid = requireUserId()
        val path = "appConfig/monetization"
        emitAll(
            db.collection("appConfig").document("monetization")
                .snapshots()
                .map { snap -> snap.toObject(MonetizationConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    suspend fun saveMonetizationConfig(
        signUpFeeEnabled: Boolean,
        signUpFeeAmountUsd: Double,
        signUpFeeProductId: String,
        monthlySubscriptionEnabled: Boolean,
        monthlySubscriptionAmountUsd: Double,
        monthlySubscriptionProductId: String,
        requirePaymentForProfilePublish: Boolean,
        billingNotes: String,
        updatedByEmail: String,
        investorStarterEnabled: Boolean = true,
        investorStarterMonthlyUsd: Double = 49.0,
        investorStarterProductId: String = "fliptrack_investor_starter_monthly",
        partnerCopilotEnabled: Boolean = true,
        partnerCopilotMonthlyUsd: Double = 149.0,
        partnerCopilotProductId: String = "fliptrack_partner_copilot_monthly",
        managedPartnershipEnabled: Boolean = true,
        managedSetupRetainerUsd: Double = 950.0,
        managedRetainerProductId: String = "fliptrack_managed_retainer",
        managedFeePercentOfRehab: Double = 10.0,
        managedMonthlyOversightUsd: Double = 495.0,
        managedProfitSplitPct: Double = 20.0
    ): Result<Unit> {
        val path = "appConfig/monetization"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("appConfig").document("monetization")
            val existing = docRef.get().await()
            val cleanStarterSku = investorStarterProductId.trim().ifBlank { "fliptrack_investor_starter_monthly" }.take(100)
            val cleanCopilotSku = partnerCopilotProductId.trim().ifBlank { "fliptrack_partner_copilot_monthly" }.take(100)
            val cleanRetainerSku = managedRetainerProductId.trim().ifBlank { "fliptrack_managed_retainer" }.take(100)

            if (existing.exists()) {
                val existingAdmins = (existing.get("adminUids") as? List<*>)
                    ?.mapNotNull { it as? String }
                    ?.takeIf { it.isNotEmpty() }
                    ?: listOf(uid)
                val updates = mutableMapOf<String, Any?>(
                    "adminUids" to existingAdmins,
                    "signUpFeeEnabled" to signUpFeeEnabled,
                    "signUpFeeAmountUsd" to signUpFeeAmountUsd.coerceIn(0.0, 5000.0),
                    "signUpFeeProductId" to signUpFeeProductId.trim().ifBlank { "fliptrack_contractor_signup_fee" }.take(100),
                    "monthlySubscriptionEnabled" to monthlySubscriptionEnabled,
                    "monthlySubscriptionAmountUsd" to monthlySubscriptionAmountUsd.coerceIn(0.0, 1000.0),
                    "monthlySubscriptionProductId" to monthlySubscriptionProductId.trim().ifBlank { "fliptrack_contractor_monthly" }.take(100),
                    "requirePaymentForProfilePublish" to requirePaymentForProfilePublish,
                    "billingNotes" to billingNotes.trim().take(500),
                    "updatedByEmail" to updatedByEmail.trim().take(120),
                    "investorStarterEnabled" to investorStarterEnabled,
                    "investorStarterMonthlyUsd" to investorStarterMonthlyUsd.coerceIn(0.0, 2000.0),
                    "investorStarterProductId" to cleanStarterSku,
                    "partnerCopilotEnabled" to partnerCopilotEnabled,
                    "partnerCopilotMonthlyUsd" to partnerCopilotMonthlyUsd.coerceIn(0.0, 5000.0),
                    "partnerCopilotProductId" to cleanCopilotSku,
                    "managedPartnershipEnabled" to managedPartnershipEnabled,
                    "managedSetupRetainerUsd" to managedSetupRetainerUsd.coerceIn(0.0, 25_000.0),
                    "managedRetainerProductId" to cleanRetainerSku,
                    "managedFeePercentOfRehab" to managedFeePercentOfRehab.coerceIn(0.0, 40.0),
                    "managedMonthlyOversightUsd" to managedMonthlyOversightUsd.coerceIn(0.0, 10_000.0),
                    "managedProfitSplitPct" to managedProfitSplitPct.coerceIn(0.0, 50.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.update(updates).await()
            } else {
                val payload = mapOf(
                    "adminUids" to listOf(uid),
                    "signUpFeeEnabled" to signUpFeeEnabled,
                    "signUpFeeAmountUsd" to signUpFeeAmountUsd.coerceIn(0.0, 5000.0),
                    "signUpFeeProductId" to signUpFeeProductId.trim().ifBlank { "fliptrack_contractor_signup_fee" }.take(100),
                    "monthlySubscriptionEnabled" to monthlySubscriptionEnabled,
                    "monthlySubscriptionAmountUsd" to monthlySubscriptionAmountUsd.coerceIn(0.0, 1000.0),
                    "monthlySubscriptionProductId" to monthlySubscriptionProductId.trim().ifBlank { "fliptrack_contractor_monthly" }.take(100),
                    "requirePaymentForProfilePublish" to requirePaymentForProfilePublish,
                    "billingNotes" to billingNotes.trim().take(500),
                    "updatedByEmail" to updatedByEmail.trim().take(120),
                    "investorStarterEnabled" to investorStarterEnabled,
                    "investorStarterMonthlyUsd" to investorStarterMonthlyUsd.coerceIn(0.0, 2000.0),
                    "investorStarterProductId" to cleanStarterSku,
                    "partnerCopilotEnabled" to partnerCopilotEnabled,
                    "partnerCopilotMonthlyUsd" to partnerCopilotMonthlyUsd.coerceIn(0.0, 5000.0),
                    "partnerCopilotProductId" to cleanCopilotSku,
                    "managedPartnershipEnabled" to managedPartnershipEnabled,
                    "managedSetupRetainerUsd" to managedSetupRetainerUsd.coerceIn(0.0, 25_000.0),
                    "managedRetainerProductId" to cleanRetainerSku,
                    "managedFeePercentOfRehab" to managedFeePercentOfRehab.coerceIn(0.0, 40.0),
                    "managedMonthlyOversightUsd" to managedMonthlyOversightUsd.coerceIn(0.0, 10_000.0),
                    "managedProfitSplitPct" to managedProfitSplitPct.coerceIn(0.0, 50.0),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Contractor Profiles (/contractors/{userId}) ---
    fun observeOwnContractorProfile(userId: String): Flow<ContractorProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "contractors/$uid"
        emitAll(
            db.collection("contractors").document(uid)
                .snapshots()
                .map { snap -> snap.toObject(ContractorProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    fun observePublishedContractors(): Flow<List<ContractorProfile>> = flow {
        val uid = requireUserId()
        val path = "contractors"
        emitAll(
            db.collection("contractors")
                .whereEqualTo("published", true)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ContractorProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun saveContractorProfile(
        businessName: String,
        contactName: String,
        phone: String,
        email: String,
        serviceArea: String,
        yearsExperience: Int,
        skills: List<String>,
        licenses: List<ContractorLicense>,
        licenseDocBase64: String?,
        bio: String,
        rateInfo: String,
        published: Boolean,
        billingPlanSelected: BillingPlanOption,
        signUpFeePaid: Boolean,
        subscriptionActive: Boolean,
        lastBillingTxRef: String,
        cashAppTag: String = "",
        venmoHandle: String = "",
        paypalMeHandle: String = "",
        zelleContact: String = "",
        customPaymentUrl: String = ""
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "contractors/$uid"
        return try {
            val cleanBiz = businessName.trim().take(120)
            val cleanContact = contactName.trim().take(80)
            require(cleanBiz.isNotBlank()) { "Business or company name is required." }
            require(cleanContact.isNotBlank()) { "Primary contact name is required." }

            val docRef = db.collection("contractors").document(uid)
            val existing = docRef.get().await()
            val licenseMaps = licenses.take(15).map { it.toFirestoreMap() }
            val cleanSkills = skills.map { it.trim().take(60) }.filter { it.isNotBlank() }.distinct().take(25)

            val cleanCashApp = cashAppTag.trim().take(60)
            val cleanVenmo = venmoHandle.trim().take(60)
            val cleanPayPal = paypalMeHandle.trim().take(80)
            val cleanZelle = zelleContact.trim().take(120)
            val cleanCustomPay = customPaymentUrl.trim().take(240)
            val methods = buildList {
                if (cleanCashApp.isNotBlank()) add("Cash App")
                if (cleanVenmo.isNotBlank()) add("Venmo")
                if (cleanPayPal.isNotBlank()) add("PayPal")
                if (cleanZelle.isNotBlank()) add("Zelle")
                if (cleanCustomPay.isNotBlank()) add("Pay Link")
            }

            if (existing.exists()) {
                val updates = mutableMapOf<String, Any?>(
                    "businessName" to cleanBiz,
                    "contactName" to cleanContact,
                    "phone" to phone.trim().take(40).ifBlank { null },
                    "email" to email.trim().take(120).ifBlank { null },
                    "serviceArea" to serviceArea.trim().take(120),
                    "yearsExperience" to yearsExperience.coerceIn(0, 80),
                    "skills" to cleanSkills,
                    "licenses" to licenseMaps,
                    "licenseDocBase64" to licenseDocBase64?.takeIf { it.isNotBlank() && it.length <= 350_000 },
                    "bio" to bio.trim().take(1000).ifBlank { null },
                    "rateInfo" to rateInfo.trim().take(80).ifBlank { null },
                    "published" to published,
                    "billingPlanSelected" to billingPlanSelected.name,
                    "signUpFeePaid" to signUpFeePaid,
                    "subscriptionActive" to subscriptionActive,
                    "lastBillingTxRef" to lastBillingTxRef.trim().take(256).ifBlank { null },
                    "cashAppTag" to cleanCashApp,
                    "venmoHandle" to cleanVenmo,
                    "paypalMeHandle" to cleanPayPal,
                    "zelleContact" to cleanZelle,
                    "customPaymentUrl" to cleanCustomPay,
                    "acceptedPaymentMethods" to methods,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.update(updates).await()
            } else {
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "businessName" to cleanBiz,
                    "contactName" to cleanContact,
                    "phone" to phone.trim().take(40).ifBlank { null },
                    "email" to email.trim().take(120).ifBlank { null },
                    "serviceArea" to serviceArea.trim().take(120),
                    "yearsExperience" to yearsExperience.coerceIn(0, 80),
                    "skills" to cleanSkills,
                    "licenses" to licenseMaps,
                    "licenseDocBase64" to licenseDocBase64?.takeIf { it.isNotBlank() && it.length <= 350_000 },
                    "bio" to bio.trim().take(1000).ifBlank { null },
                    "rateInfo" to rateInfo.trim().take(80).ifBlank { null },
                    "published" to published,
                    "billingPlanSelected" to billingPlanSelected.name,
                    "signUpFeePaid" to signUpFeePaid,
                    "subscriptionActive" to subscriptionActive,
                    "lastBillingTxRef" to lastBillingTxRef.trim().take(256).ifBlank { null },
                    "cashAppTag" to cleanCashApp,
                    "venmoHandle" to cleanVenmo,
                    "paypalMeHandle" to cleanPayPal,
                    "zelleContact" to cleanZelle,
                    "customPaymentUrl" to cleanCustomPay,
                    "acceptedPaymentMethods" to methods,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Project Estimates (Location, Photo Vision, DIY vs Pro Labor) ---
    fun observeEstimates(projectId: String, userId: String): Flow<List<ProjectEstimate>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "projects/$projectId/estimates"
        emitAll(
            db.collection("projects").document(projectId).collection("estimates")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ProjectEstimate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun saveProjectEstimate(
        project: FlipProject,
        title: String,
        locationQuery: String,
        regionMultiplier: Double,
        sqft: Long,
        conditionTier: ConditionTier,
        aiObservedSummary: String,
        sourcePhotoBase64: String?,
        items: List<EstimateLineItem>,
        estimatedWeeks: Long,
        estimatedArvUplift: Double
    ): Result<String> {
        val path = "projects/${project.id}/estimates"
        return try {
            val uid = requireUserId()
            require(items.isNotEmpty()) { "At least one estimate line item is required." }
            val safeItems = items.take(40)
            val totalMat = safeItems.sumOf { it.materialCost.coerceAtLeast(0.0) }
            val totalProLab = safeItems.sumOf { it.proLaborCost.coerceAtLeast(0.0) }
            val totalSelected = safeItems.sumOf { it.effectiveCost() }

            val docRef = db.collection("projects").document(project.id)
                .collection("estimates").document()
            val payload = mutableMapOf<String, Any?>(
                "projectId" to project.id,
                "authorId" to uid,
                "memberUids" to project.memberUids,
                "title" to title.trim().ifBlank { "Scope Estimate" }.take(140),
                "locationQuery" to locationQuery.trim().take(160),
                "regionMultiplier" to regionMultiplier.coerceIn(0.5, 3.0),
                "propertySector" to project.sectorEnum().name,
                "projectScale" to project.scaleEnum().name,
                "sqft" to sqft.coerceIn(10L, 1_000_000L),
                "conditionTier" to conditionTier.name,
                "aiObservedSummary" to aiObservedSummary.trim().take(2000).ifBlank { null },
                "sourcePhotoBase64" to sourcePhotoBase64?.takeIf { it.isNotBlank() && it.length <= 350_000 },
                "items" to safeItems.map { it.toFirestoreMap() },
                "totalMaterialCost" to totalMat,
                "totalProLaborCost" to totalProLab,
                "totalSelectedCost" to totalSelected,
                "estimatedWeeks" to estimatedWeeks.coerceIn(1L, 260L),
                "estimatedArvUplift" to estimatedArvUplift.coerceAtLeast(0.0),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateEstimateItems(
        projectId: String,
        estimateId: String,
        items: List<EstimateLineItem>
    ): Result<Unit> {
        val path = "projects/$projectId/estimates/$estimateId"
        return try {
            requireUserId()
            require(items.isNotEmpty()) { "Estimate must retain at least one item." }
            val safeItems = items.take(40)
            val totalMat = safeItems.sumOf { it.materialCost.coerceAtLeast(0.0) }
            val totalProLab = safeItems.sumOf { it.proLaborCost.coerceAtLeast(0.0) }
            val totalSelected = safeItems.sumOf { it.effectiveCost() }

            db.collection("projects").document(projectId)
                .collection("estimates").document(estimateId)
                .update(
                    mapOf(
                        "items" to safeItems.map { it.toFirestoreMap() },
                        "totalMaterialCost" to totalMat,
                        "totalProLaborCost" to totalProLab,
                        "totalSelectedCost" to totalSelected,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteEstimate(projectId: String, estimateId: String): Result<Unit> {
        val path = "projects/$projectId/estimates/$estimateId"
        return try {
            requireUserId()
            db.collection("projects").document(projectId)
                .collection("estimates").document(estimateId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Accounting & Expenses Ledger ---
    fun observeExpenses(projectId: String, userId: String): Flow<List<AccountingExpense>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "projects/$projectId/expenses"
        emitAll(
            db.collection("projects").document(projectId).collection("expenses")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AccountingExpense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun addAccountingExpense(
        project: FlipProject,
        title: String,
        vendor: String,
        category: ExpenseCategory,
        amount: Double,
        dateLabel: String,
        paymentMethod: String,
        taxDeductible: Boolean,
        paid: Boolean,
        receiptBase64: String?,
        notes: String
    ): Result<Unit> {
        val path = "projects/${project.id}/expenses"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(140)
            require(cleanTitle.isNotBlank()) { "Expense title is required." }
            require(amount >= 0.0) { "Amount cannot be negative." }

            val payload = mutableMapOf<String, Any?>(
                "projectId" to project.id,
                "authorId" to uid,
                "memberUids" to project.memberUids,
                "title" to cleanTitle,
                "vendor" to vendor.trim().take(120).ifBlank { null },
                "category" to category.name,
                "amount" to amount,
                "dateLabel" to dateLabel.trim().ifBlank { "Today" }.take(40),
                "paymentMethod" to paymentMethod.trim().take(40).ifBlank { null },
                "taxDeductible" to taxDeductible,
                "paid" to paid,
                "receiptBase64" to receiptBase64?.takeIf { it.isNotBlank() && it.length <= 350_000 },
                "notes" to notes.trim().take(500).ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            db.collection("projects").document(project.id)
                .collection("expenses").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleExpensePaid(projectId: String, expenseId: String, paid: Boolean): Result<Unit> {
        val path = "projects/$projectId/expenses/$expenseId"
        return try {
            requireUserId()
            db.collection("projects").document(projectId)
                .collection("expenses").document(expenseId)
                .update(mapOf("paid" to paid, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAccountingExpense(projectId: String, expenseId: String): Result<Unit> {
        val path = "projects/$projectId/expenses/$expenseId"
        return try {
            requireUserId()
            db.collection("projects").document(projectId)
                .collection("expenses").document(expenseId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Partner Platform Memberships & Beginner Academy Progress ---
    fun observePartnerMembership(userId: String): Flow<PartnerMembership?> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "partnerMemberships/$uid"
        emitAll(
            db.collection("partnerMemberships").document(uid)
                .snapshots()
                .map { snap -> snap.toObject(PartnerMembership::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    suspend fun ensureOrSavePartnerMembership(
        tier: PartnerTier = PartnerTier.FREE_PREVIEW,
        referredByCode: String? = null,
        partnershipLinkUsed: String? = null,
        completedJourneySteps: List<String>? = null,
        completedLessonIds: List<String>? = null,
        playPurchaseToken: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "partnerMemberships/$uid"
        return try {
            val docRef = db.collection("partnerMemberships").document(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "tier" to tier.name,
                    "active" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                referredByCode?.trim()?.takeIf { it.isNotBlank() }?.let { updates["referredByCode"] = it.take(40) }
                partnershipLinkUsed?.trim()?.takeIf { it.isNotBlank() }?.let { updates["partnershipLinkUsed"] = it.take(400) }
                completedJourneySteps?.let { updates["completedJourneySteps"] = it.distinct().take(20) }
                completedLessonIds?.let { updates["completedLessonIds"] = it.distinct().take(40) }
                playPurchaseToken?.trim()?.takeIf { it.length >= 8 }?.let { updates["playPurchaseToken"] = it.take(256) }
                docRef.update(updates).await()
            } else {
                val refCode = "PARTNER-${generateInviteCode()}"
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "tier" to tier.name,
                    "referralCode" to refCode,
                    "referredByCode" to referredByCode?.trim()?.take(40)?.ifBlank { null },
                    "partnershipLinkUsed" to partnershipLinkUsed?.trim()?.take(400)?.ifBlank { null },
                    "completedJourneySteps" to (completedJourneySteps ?: emptyList<String>()),
                    "completedLessonIds" to (completedLessonIds ?: emptyList<String>()),
                    "active" to true,
                    "playPurchaseToken" to playPurchaseToken?.trim()?.takeIf { it.length >= 8 }?.take(256),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Turnkey "We Take the Wheel" Managed Flip Requests ---
    fun observeManagedRequests(userId: String): Flow<List<ManagedProjectRequest>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "managedRequests"
        emitAll(
            db.collection("managedRequests")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ManagedProjectRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun submitManagedProjectRequest(
        project: FlipProject,
        userName: String,
        location: String,
        feeModel: ManagedFeeModel,
        estimatedMgmtFeeUsd: Double,
        setupRetainerUsd: Double,
        partnershipCode: String,
        contactPhone: String,
        contactEmail: String,
        notes: String
    ): Result<String> {
        val path = "managedRequests"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("managedRequests").document()
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "userName" to userName.trim().ifBlank { "Investor Partner" }.take(80),
                "projectId" to project.id,
                "projectTitle" to project.title.trim().take(120),
                "propertyAddress" to project.address.trim().take(200).ifBlank { null },
                "location" to location.trim().take(160).ifBlank { null },
                "rehabBudget" to project.rehabBudget.coerceAtLeast(0.0),
                "estimatedMgmtFeeUsd" to estimatedMgmtFeeUsd.coerceAtLeast(0.0),
                "setupRetainerUsd" to setupRetainerUsd.coerceAtLeast(0.0),
                "feeModel" to feeModel.name,
                "partnershipCode" to partnershipCode.trim().take(60).ifBlank { null },
                "contactPhone" to contactPhone.trim().take(40).ifBlank { null },
                "contactEmail" to contactEmail.trim().take(120).ifBlank { null },
                "notes" to notes.trim().take(1000).ifBlank { null },
                "retainerPaid" to false,
                "status" to "SUBMITTED",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markManagedRetainerPaid(requestId: String, purchaseToken: String): Result<Unit> {
        val path = "managedRequests/$requestId"
        return try {
            requireUserId()
            require(purchaseToken.length >= 8) { "Invalid Play purchase token." }
            db.collection("managedRequests").document(requestId)
                .update(
                    mapOf(
                        "retainerPaid" to true,
                        "billingTxRef" to purchaseToken.take(256),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Contractor CRM: Customer Contacts, Client Estimates & Invoices ---
    fun observeContractorCustomers(userId: String): Flow<List<ContractorCustomer>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "contractors/$uid/customers"
        emitAll(
            db.collection("contractors").document(uid).collection("customers")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ContractorCustomer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.fullName.lowercase() }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun saveContractorCustomer(
        customerId: String?,
        fullName: String,
        companyName: String,
        phone: String,
        email: String,
        propertyAddress: String,
        cityStateZip: String,
        projectSector: PropertySector,
        notes: String
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "contractors/$uid/customers"
        return try {
            val cleanName = fullName.trim().take(100)
            require(cleanName.isNotBlank()) { "Customer name is required." }
            val col = db.collection("contractors").document(uid).collection("customers")
            val docRef = if (customerId.isNullOrBlank()) col.document() else col.document(customerId)

            if (!customerId.isNullOrBlank()) {
                val updates = mapOf<String, Any>(
                    "fullName" to cleanName,
                    "companyName" to companyName.trim().take(120),
                    "phone" to phone.trim().take(40),
                    "email" to email.trim().take(120),
                    "propertyAddress" to propertyAddress.trim().take(200),
                    "cityStateZip" to cityStateZip.trim().take(120),
                    "projectSector" to projectSector.name,
                    "notes" to notes.trim().take(800),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            } else {
                val payload = mapOf<String, Any>(
                    "contractorUid" to uid,
                    "fullName" to cleanName,
                    "companyName" to companyName.trim().take(120),
                    "phone" to phone.trim().take(40),
                    "email" to email.trim().take(120),
                    "propertyAddress" to propertyAddress.trim().take(200),
                    "cityStateZip" to cityStateZip.trim().take(120),
                    "projectSector" to projectSector.name,
                    "notes" to notes.trim().take(800),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteContractorCustomer(customerId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "contractors/$uid/customers/$customerId"
        return try {
            db.collection("contractors").document(uid).collection("customers").document(customerId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeContractorEstimates(userId: String): Flow<List<ContractorEstimate>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "contractors/$uid/estimates"
        emitAll(
            db.collection("contractors").document(uid).collection("estimates")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ContractorEstimate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun saveContractorEstimate(
        estimateId: String?,
        customerId: String,
        customerName: String,
        customerPhone: String,
        customerEmail: String,
        propertyAddress: String,
        title: String,
        propertySector: PropertySector,
        items: List<ContractorLineItem>,
        taxPct: Double,
        discountUsd: Double,
        validUntilLabel: String,
        notes: String,
        status: ContractorEstimateStatus
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "contractors/$uid/estimates"
        return try {
            val cleanCustomer = customerName.trim().take(100)
            val cleanTitle = title.trim().take(140)
            require(cleanCustomer.isNotBlank()) { "Customer name is required." }
            require(cleanTitle.isNotBlank()) { "Estimate title is required." }
            val cleanItems = items.filter { it.description.isNotBlank() }.take(50)
            require(cleanItems.isNotEmpty()) { "Add at least one line item." }

            val subtotal = cleanItems.sumOf { it.lineTotal() }
            val clampedTaxPct = taxPct.coerceIn(0.0, 30.0)
            val cleanDiscount = discountUsd.coerceAtLeast(0.0)
            val taxableBase = (subtotal - cleanDiscount).coerceAtLeast(0.0)
            val taxAmount = taxableBase * (clampedTaxPct / 100.0)
            val totalAmount = (taxableBase + taxAmount).coerceAtLeast(0.0)

            val col = db.collection("contractors").document(uid).collection("estimates")
            val docRef = if (estimateId.isNullOrBlank()) col.document() else col.document(estimateId)

            if (!estimateId.isNullOrBlank()) {
                val updates = mapOf<String, Any>(
                    "customerId" to customerId.trim().take(128),
                    "customerName" to cleanCustomer,
                    "customerPhone" to customerPhone.trim().take(40),
                    "customerEmail" to customerEmail.trim().take(120),
                    "propertyAddress" to propertyAddress.trim().take(200),
                    "title" to cleanTitle,
                    "propertySector" to propertySector.name,
                    "items" to cleanItems.map { it.toFirestoreMap() },
                    "subtotal" to subtotal,
                    "taxPct" to clampedTaxPct,
                    "taxAmount" to taxAmount,
                    "discountUsd" to cleanDiscount,
                    "totalAmount" to totalAmount,
                    "validUntilLabel" to validUntilLabel.trim().take(60),
                    "notes" to notes.trim().take(1000),
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            } else {
                val payload = mapOf<String, Any>(
                    "contractorUid" to uid,
                    "customerId" to customerId.trim().take(128),
                    "customerName" to cleanCustomer,
                    "customerPhone" to customerPhone.trim().take(40),
                    "customerEmail" to customerEmail.trim().take(120),
                    "propertyAddress" to propertyAddress.trim().take(200),
                    "title" to cleanTitle,
                    "propertySector" to propertySector.name,
                    "items" to cleanItems.map { it.toFirestoreMap() },
                    "subtotal" to subtotal,
                    "taxPct" to clampedTaxPct,
                    "taxAmount" to taxAmount,
                    "discountUsd" to cleanDiscount,
                    "totalAmount" to totalAmount,
                    "validUntilLabel" to validUntilLabel.trim().take(60),
                    "notes" to notes.trim().take(1000),
                    "status" to status.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateContractorEstimateStatus(estimateId: String, status: ContractorEstimateStatus): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "contractors/$uid/estimates/$estimateId"
        return try {
            db.collection("contractors").document(uid).collection("estimates").document(estimateId)
                .update(mapOf("status" to status.name, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteContractorEstimate(estimateId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "contractors/$uid/estimates/$estimateId"
        return try {
            db.collection("contractors").document(uid).collection("estimates").document(estimateId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeContractorInvoices(userId: String): Flow<List<ContractorInvoice>> = flow {
        val uid = requireUserId()
        check(uid == userId)
        val path = "contractors/$uid/invoices"
        emitAll(
            db.collection("contractors").document(uid).collection("invoices")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ContractorInvoice::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun convertEstimateToInvoice(
        estimate: ContractorEstimate,
        profile: ContractorProfile?,
        dueDateLabel: String = "Due Upon Receipt"
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "contractors/$uid/invoices"
        return try {
            val invoiceNumber = generateInvoiceNumber()
            val invRef = db.collection("contractors").document(uid).collection("invoices").document()
            val payload = mapOf<String, Any>(
                "contractorUid" to uid,
                "invoiceNumber" to invoiceNumber,
                "sourceEstimateId" to estimate.id,
                "customerId" to estimate.customerId.take(128),
                "customerName" to estimate.customerName.take(100),
                "customerPhone" to estimate.customerPhone.take(40),
                "customerEmail" to estimate.customerEmail.take(120),
                "propertyAddress" to estimate.propertyAddress.take(200),
                "title" to estimate.title.take(140),
                "propertySector" to estimate.propertySector,
                "items" to estimate.items,
                "subtotal" to estimate.subtotal.coerceAtLeast(0.0),
                "taxPct" to estimate.taxPct.coerceIn(0.0, 30.0),
                "taxAmount" to estimate.taxAmount.coerceAtLeast(0.0),
                "discountUsd" to estimate.discountUsd.coerceAtLeast(0.0),
                "totalAmount" to estimate.totalAmount.coerceAtLeast(0.0),
                "amountPaid" to 0.0,
                "balanceDue" to estimate.totalAmount.coerceAtLeast(0.0),
                "dueDateLabel" to dueDateLabel.trim().take(60).ifBlank { "Due Upon Receipt" },
                "notes" to estimate.notes.take(1000),
                "status" to InvoiceStatus.UNPAID.name,
                "cashAppTag" to profile?.cashAppTag.orEmpty().take(60),
                "venmoHandle" to profile?.venmoHandle.orEmpty().take(60),
                "paypalMeHandle" to profile?.paypalMeHandle.orEmpty().take(80),
                "zelleContact" to profile?.zelleContact.orEmpty().take(120),
                "customPaymentUrl" to profile?.customPaymentUrl.orEmpty().take(240),
                "paymentNote" to "Invoice $invoiceNumber • ${estimate.title}".take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            invRef.set(payload).await()
            db.collection("contractors").document(uid).collection("estimates").document(estimate.id)
                .update(
                    mapOf(
                        "status" to ContractorEstimateStatus.CONVERTED.name,
                        "convertedInvoiceId" to invRef.id,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(invRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveContractorInvoice(
        customerId: String,
        customerName: String,
        customerPhone: String,
        customerEmail: String,
        propertyAddress: String,
        title: String,
        propertySector: PropertySector,
        items: List<ContractorLineItem>,
        taxPct: Double,
        discountUsd: Double,
        dueDateLabel: String,
        notes: String,
        profile: ContractorProfile?
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "contractors/$uid/invoices"
        return try {
            val cleanCustomer = customerName.trim().take(100)
            val cleanTitle = title.trim().take(140)
            require(cleanCustomer.isNotBlank()) { "Customer name is required." }
            require(cleanTitle.isNotBlank()) { "Invoice title is required." }
            val cleanItems = items.filter { it.description.isNotBlank() }.take(50)
            require(cleanItems.isNotEmpty()) { "Add at least one line item." }

            val subtotal = cleanItems.sumOf { it.lineTotal() }
            val clampedTaxPct = taxPct.coerceIn(0.0, 30.0)
            val cleanDiscount = discountUsd.coerceAtLeast(0.0)
            val taxableBase = (subtotal - cleanDiscount).coerceAtLeast(0.0)
            val taxAmount = taxableBase * (clampedTaxPct / 100.0)
            val totalAmount = (taxableBase + taxAmount).coerceAtLeast(0.0)
            val invoiceNumber = generateInvoiceNumber()

            val invRef = db.collection("contractors").document(uid).collection("invoices").document()
            val payload = mapOf<String, Any>(
                "contractorUid" to uid,
                "invoiceNumber" to invoiceNumber,
                "customerId" to customerId.trim().take(128),
                "customerName" to cleanCustomer,
                "customerPhone" to customerPhone.trim().take(40),
                "customerEmail" to customerEmail.trim().take(120),
                "propertyAddress" to propertyAddress.trim().take(200),
                "title" to cleanTitle,
                "propertySector" to propertySector.name,
                "items" to cleanItems.map { it.toFirestoreMap() },
                "subtotal" to subtotal,
                "taxPct" to clampedTaxPct,
                "taxAmount" to taxAmount,
                "discountUsd" to cleanDiscount,
                "totalAmount" to totalAmount,
                "amountPaid" to 0.0,
                "balanceDue" to totalAmount,
                "dueDateLabel" to dueDateLabel.trim().take(60).ifBlank { "Due Upon Receipt" },
                "notes" to notes.trim().take(1000),
                "status" to InvoiceStatus.UNPAID.name,
                "cashAppTag" to profile?.cashAppTag.orEmpty().take(60),
                "venmoHandle" to profile?.venmoHandle.orEmpty().take(60),
                "paypalMeHandle" to profile?.paypalMeHandle.orEmpty().take(80),
                "zelleContact" to profile?.zelleContact.orEmpty().take(120),
                "customPaymentUrl" to profile?.customPaymentUrl.orEmpty().take(240),
                "paymentNote" to "Invoice $invoiceNumber • $cleanTitle".take(300),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            invRef.set(payload).await()
            Result.success(invRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordInvoicePayment(
        invoice: ContractorInvoice,
        newTotalAmountPaid: Double,
        profile: ContractorProfile?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "contractors/$uid/invoices/${invoice.id}"
        return try {
            val paidClamped = newTotalAmountPaid.coerceIn(0.0, invoice.totalAmount.coerceAtLeast(0.0))
            val balance = (invoice.totalAmount - paidClamped).coerceAtLeast(0.0)
            val status = when {
                balance <= 0.01 -> InvoiceStatus.PAID
                paidClamped > 0.0 -> InvoiceStatus.PARTIAL
                else -> InvoiceStatus.UNPAID
            }
            val updates = mutableMapOf<String, Any>(
                "amountPaid" to paidClamped,
                "balanceDue" to balance,
                "status" to status.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (profile != null) {
                updates["cashAppTag"] = profile.cashAppTag.take(60)
                updates["venmoHandle"] = profile.venmoHandle.take(60)
                updates["paypalMeHandle"] = profile.paypalMeHandle.take(80)
                updates["zelleContact"] = profile.zelleContact.take(120)
                updates["customPaymentUrl"] = profile.customPaymentUrl.take(240)
            }
            db.collection("contractors").document(uid).collection("invoices").document(invoice.id)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveContractorProfileFields(fields: Map<String, Any>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "contractors/$uid"
        return try {
            db.collection("contractors").document(uid).set(fields, com.google.firebase.firestore.SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteContractorInvoice(invoiceId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "contractors/$uid/invoices/$invoiceId"
        return try {
            db.collection("contractors").document(uid).collection("invoices").document(invoiceId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Contractor Gigs & Bid Board ---
    fun observeContractorGigs(): Flow<List<ContractorGig>> =
        db.collection("contractor_gigs")
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.toObject(ContractorGig::class.java) }
            }

    suspend fun createContractorGig(title: String, description: String, address: String, budget: Double, sector: PropertySector, photoBase64: String): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val payload = mapOf(
                "posterUid" to uid,
                "posterName" to (auth.currentUser?.displayName ?: "Project Buddy User"),
                "title" to title.trim().take(120),
                "description" to description.trim().take(500),
                "propertyAddress" to address.trim().take(160),
                "budgetUsd" to budget.coerceAtLeast(0.0),
                "sector" to sector.name,
                "status" to "PENDING_APPROVAL",
                "photoBase64" to photoBase64,
                "aiUpsellSuggestions" to "AI Recommendation: Consider upgrading finishes (e.g. quartz countertops, LVP flooring) and adding premium hardware to boost ROI before listing on the contractor bid board.",
                "aiRecommendedApproach" to "AI Approach: Phase 1 Demo & Prep -> Phase 2 Rough-In -> Phase 3 Finishes. Estimated duration: 3-5 weeks.",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val ref = db.collection("contractor_gigs").add(payload).await()
            Result.success(ref.id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun approveOrUpdateGigStatus(gigId: String, newStatus: String, approverEmail: String): Result<Unit> {
        return try {
            db.collection("contractor_gigs").document(gigId).update(
                mapOf(
                    "status" to newStatus,
                    "approvedByManagerEmail" to approverEmail,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Retailer Accounts & Kickbacks ---
    fun observeRetailerAccounts(userId: String): Flow<List<RetailerAccountLink>> =
        db.collection("users").document(userId).collection("retailer_accounts")
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.toObject(RetailerAccountLink::class.java) }
            }

    suspend fun linkRetailerAccount(retailerName: String, accountNumber: String, loginEmail: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val payload = mapOf(
                "ownerUid" to uid,
                "retailerName" to retailerName,
                "accountNumber" to accountNumber.trim().take(80),
                "loginEmail" to loginEmail.trim().take(120),
                "connected" to true,
                "kickbackPercent" to 3.5,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).collection("retailer_accounts").document(retailerName.lowercase().replace(" ", "_"))
                .set(payload).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeAdminKickbacks(): Flow<List<AdminKickbackRecord>> =
        db.collection("admin_kickbacks")
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.toObject(AdminKickbackRecord::class.java) }
            }

    suspend fun recordAdminKickback(retailerName: String, orderNumber: String, projectName: String, orderAmount: Double): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val commission = orderAmount * 0.035
            val payload = mapOf(
                "adminUid" to uid,
                "retailerName" to retailerName,
                "orderNumber" to orderNumber.trim().take(60),
                "customerOrProjectName" to projectName.trim().take(100),
                "orderAmountUsd" to orderAmount.coerceAtLeast(0.0),
                "commissionPercent" to 3.5,
                "commissionEarnedUsd" to commission,
                "payoutStatus" to "PENDING",
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("admin_kickbacks").add(payload).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun generateInvoiceNumber(): String {
        val rnd = SecureRandom()
        val year = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        val suffix = 1000 + rnd.nextInt(9000)
        return "INV-$year-$suffix"
    }

    private fun generateInviteCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val rnd = SecureRandom()
        return buildString(6) {
            repeat(6) { append(chars[rnd.nextInt(chars.length)]) }
        }
    }
}
