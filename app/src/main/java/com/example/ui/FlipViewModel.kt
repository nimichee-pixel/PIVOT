package com.example.ui

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.billing.PlayBillingManager
import com.example.billing.PlayBillingStatus
import com.example.billing.VerifiedPlayPurchase
import com.example.data.model.AccountingExpense
import com.example.data.model.AiDesignResult
import com.example.data.model.AiDesignType
import com.example.data.model.AutoReportCadence
import com.example.data.model.BillingPlanOption
import com.example.data.model.ConditionTier
import com.example.data.model.ContractorCustomer
import com.example.data.model.ContractorEstimate
import com.example.data.model.ContractorEstimateStatus
import com.example.data.model.ContractorInvoice
import com.example.data.model.ContractorLicense
import com.example.data.model.ContractorLineItem
import com.example.data.model.ContractorPaymentHelper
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
import com.example.data.model.ProjectPhoto
import com.example.data.model.ProjectScale
import com.example.data.model.PropertySector
import com.example.data.model.Retailer
import com.example.data.model.TaskStatus
import com.example.data.model.AdminKickbackRecord
import com.example.data.model.ContractorGig
import com.example.data.model.RetailerAccountLink
import com.example.data.model.TeamRole
import com.example.data.model.UserProfile
import com.example.data.remote.MlsAndAddressClient
import com.example.data.remote.MlsPullResult
import com.example.data.remote.NominatimAddressResult
import com.example.data.repository.AiDesignRepository
import com.example.data.repository.AiEstimateState
import com.example.data.repository.AiImageState
import com.example.data.repository.AiListingState
import com.example.data.repository.AiTutorialState
import com.example.data.repository.FlipRepository
import com.example.domain.CatalogMaterialTemplate
import com.example.domain.FinancialCalculator
import com.example.domain.FinancialSummary
import com.example.domain.FloorPlanProcessor
import com.example.domain.RetailerCatalog
import com.example.notifications.InAppAlert
import com.example.notifications.ProjectNotificationManager
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@OptIn(ExperimentalCoroutinesApi::class)
class FlipViewModel(
    private val repository: FlipRepository,
    private val aiRepository: AiDesignRepository,
    private val mlsClient: MlsAndAddressClient,
    private val notificationManager: ProjectNotificationManager,
    private val currentUserId: String,
    private val initialDisplayName: String,
    private val initialEmail: String,
    appContext: android.content.Context
) : ViewModel() {

    private val _selectedProjectId = MutableStateFlow<String?>(null)
    val selectedProjectId: StateFlow<String?> = _selectedProjectId.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _liveAlerts = MutableStateFlow<List<InAppAlert>>(emptyList())
    val liveAlerts: StateFlow<List<InAppAlert>> = _liveAlerts.asStateFlow()

    private val _addressResults = MutableStateFlow<List<NominatimAddressResult>>(emptyList())
    val addressResults: StateFlow<List<NominatimAddressResult>> = _addressResults.asStateFlow()

    private val _isMlsBusy = MutableStateFlow(false)
    val isMlsBusy: StateFlow<Boolean> = _isMlsBusy.asStateFlow()

    private val _currentLanguage = MutableStateFlow("en")
    val currentLanguage: StateFlow<String> = _currentLanguage.asStateFlow()

    fun setLanguage(langCode: String) {
        _currentLanguage.value = langCode
        _actionMessage.value = "App language switched to ${langCode.uppercase()}"
    }

    fun translateUiText(enText: String): String {
        val lang = _currentLanguage.value
        if (lang == "en") return enText
        val dict = mapOf(
            "Project Buddy" to mapOf("es" to "Project Buddy", "fr" to "Project Buddy", "pt" to "Project Buddy", "zh" to "项目伙伴"),
            "New Project" to mapOf("es" to "Nuevo Proyecto", "fr" to "Nouveau Projet", "pt" to "Novo Projeto", "zh" to "新项目"),
            "Estimates" to mapOf("es" to "Estimados", "fr" to "Devis", "pt" to "Orçamentos", "zh" to "估算"),
            "Invoices" to mapOf("es" to "Facturas", "fr" to "Factures", "pt" to "Faturas", "zh" to "发票"),
            "Customer" to mapOf("es" to "Cliente", "fr" to "Client", "pt" to "Cliente", "zh" to "客户"),
            "Contractor Suite" to mapOf("es" to "Suite de Contratista", "fr" to "Suite Entrepreneur", "pt" to "Suíte de Empreiteiro", "zh" to "承包商套件"),
            "AI Customer Homepage" to mapOf("es" to "Página de Cliente IA", "fr" to "Page d'Accueil Client IA", "pt" to "Página Inicial do Cliente IA", "zh" to "AI客户主页")
        )
        return dict[enText]?.get(lang) ?: enText
    }

    fun generateAiPortfolioPresentation(projectTitle: String, address: String, beforePhotoCount: Int, afterPhotoCount: Int): String {
        _actionMessage.value = "AI Before & After portfolio presentation generated and ready for social media posting!"
        return "Stunning Before & After Transformation at $address ($projectTitle). Featuring $beforePhotoCount before captures and $afterPhotoCount finished portfolio highlights. Crafted by Project Buddy AI."
    }

    private var knownUpdateIds = emptySet<String>()
    private var updatesInitializedForProject: String? = null
    private var knownPhotoIds = emptySet<String>()
    private var photosInitializedForProject: String? = null

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { error ->
            unwrapFirestoreErrorOrThrow(error, "userProfile")
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val projectsState: StateFlow<UiState<List<FlipProject>>> = repository.observeProjects(currentUserId)
        .map<List<FlipProject>, UiState<List<FlipProject>>> { projects ->
            val currentSel = _selectedProjectId.value
            if (currentSel == null || projects.none { it.id == currentSel }) {
                _selectedProjectId.value = projects.firstOrNull()?.id
            }
            UiState.Success(projects)
        }
        .catch { error ->
            val msg = unwrapFirestoreErrorOrThrow(error, "projects")
            emit(UiState.Error(msg))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val activeProject: StateFlow<FlipProject?> = combine(projectsState, _selectedProjectId) { state, selId ->
        val list = (state as? UiState.Success)?.data.orEmpty()
        list.firstOrNull { it.id == selId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private fun <T> activeSubcollectionFlow(
        streamFactory: (String) -> Flow<List<T>>,
        label: String
    ): StateFlow<UiState<List<T>>> =
        activeProject
            .flatMapLatest { project ->
                if (project == null) {
                    flowOf(UiState.Success(emptyList()))
                } else {
                    streamFactory(project.id)
                        .map<List<T>, UiState<List<T>>> { UiState.Success(it) }
                        .catch { error ->
                            val msg = unwrapFirestoreErrorOrThrow(error, label)
                            emit(UiState.Error(msg))
                        }
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val updatesState: StateFlow<UiState<List<DailyUpdate>>> =
        activeSubcollectionFlow({ pid -> repository.observeUpdates(pid, currentUserId) }, "updates")

    val tasksState: StateFlow<UiState<List<FlipTask>>> =
        activeSubcollectionFlow({ pid -> repository.observeTasks(pid, currentUserId) }, "tasks")

    val materialsState: StateFlow<UiState<List<MaterialItem>>> =
        activeSubcollectionFlow({ pid -> repository.observeMaterials(pid, currentUserId) }, "materials")

    val photosState: StateFlow<UiState<List<ProjectPhoto>>> =
        activeSubcollectionFlow({ pid -> repository.observePhotos(pid, currentUserId) }, "photos")

    val floorPlansState: StateFlow<UiState<List<FloorPlanScan>>> =
        activeSubcollectionFlow({ pid -> repository.observeFloorPlans(pid, currentUserId) }, "floorPlans")

    val finishesState: StateFlow<UiState<List<FinishSpec>>> =
        activeSubcollectionFlow({ pid -> repository.observeFinishes(pid, currentUserId) }, "finishes")

    val aiDesignsState: StateFlow<UiState<List<AiDesignResult>>> =
        activeSubcollectionFlow({ pid -> repository.observeAiDesigns(pid, currentUserId) }, "aiDesigns")

    val estimatesState: StateFlow<UiState<List<ProjectEstimate>>> =
        activeSubcollectionFlow({ pid -> repository.observeEstimates(pid, currentUserId) }, "estimates")

    val expensesState: StateFlow<UiState<List<AccountingExpense>>> =
        activeSubcollectionFlow({ pid -> repository.observeExpenses(pid, currentUserId) }, "expenses")

    val partnerMembership: StateFlow<PartnerMembership?> = repository.observePartnerMembership(currentUserId)
        .catch { error ->
            unwrapFirestoreErrorOrThrow(error, "partnerMembership")
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val managedRequestsState: StateFlow<UiState<List<ManagedProjectRequest>>> =
        repository.observeManagedRequests(currentUserId)
            .map<List<ManagedProjectRequest>, UiState<List<ManagedProjectRequest>>> { UiState.Success(it) }
            .catch { error ->
                val msg = unwrapFirestoreErrorOrThrow(error, "managedRequests")
                emit(UiState.Error(msg))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _activePartnerRefCode = MutableStateFlow<String?>(null)
    val activePartnerRefCode: StateFlow<String?> = _activePartnerRefCode.asStateFlow()

    val monetizationConfig: StateFlow<MonetizationConfig?> = repository.observeMonetizationConfig()
        .catch { error ->
            unwrapFirestoreErrorOrThrow(error, "monetizationConfig")
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val ownContractorProfile: StateFlow<ContractorProfile?> = repository.observeOwnContractorProfile(currentUserId)
        .catch { error ->
            unwrapFirestoreErrorOrThrow(error, "ownContractorProfile")
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val publishedContractorsState: StateFlow<UiState<List<ContractorProfile>>> =
        repository.observePublishedContractors()
            .map<List<ContractorProfile>, UiState<List<ContractorProfile>>> { UiState.Success(it) }
            .catch { error ->
                val msg = unwrapFirestoreErrorOrThrow(error, "contractors")
                emit(UiState.Error(msg))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val contractorCustomersState: StateFlow<UiState<List<ContractorCustomer>>> =
        repository.observeContractorCustomers(currentUserId)
            .map<List<ContractorCustomer>, UiState<List<ContractorCustomer>>> { UiState.Success(it) }
            .catch { error ->
                val msg = unwrapFirestoreErrorOrThrow(error, "contractorCustomers")
                emit(UiState.Error(msg))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val contractorEstimatesState: StateFlow<UiState<List<ContractorEstimate>>> =
        repository.observeContractorEstimates(currentUserId)
            .map<List<ContractorEstimate>, UiState<List<ContractorEstimate>>> { UiState.Success(it) }
            .catch { error ->
                val msg = unwrapFirestoreErrorOrThrow(error, "contractorEstimates")
                emit(UiState.Error(msg))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val contractorInvoicesState: StateFlow<UiState<List<ContractorInvoice>>> =
        repository.observeContractorInvoices(currentUserId)
            .map<List<ContractorInvoice>, UiState<List<ContractorInvoice>>> { UiState.Success(it) }
            .catch { error ->
                val msg = unwrapFirestoreErrorOrThrow(error, "contractorInvoices")
                emit(UiState.Error(msg))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _aiListingState = MutableStateFlow<AiListingState>(AiListingState.Idle)
    val aiListingState: StateFlow<AiListingState> = _aiListingState.asStateFlow()

    private val _aiImageState = MutableStateFlow<AiImageState>(AiImageState.Idle)
    val aiImageState: StateFlow<AiImageState> = _aiImageState.asStateFlow()

    private val _aiEstimateState = MutableStateFlow<AiEstimateState>(AiEstimateState.Idle)
    val aiEstimateState: StateFlow<AiEstimateState> = _aiEstimateState.asStateFlow()

    private val _aiTutorialState = MutableStateFlow<AiTutorialState>(AiTutorialState.Idle)
    val aiTutorialState: StateFlow<AiTutorialState> = _aiTutorialState.asStateFlow()

    private var listingJob: Job? = null
    private var imageJob: Job? = null
    private var estimateJob: Job? = null
    private var tutorialJob: Job? = null
    private var pendingManagedRequestId: String? = null

    private val billingManager = PlayBillingManager(appContext) { purchase ->
        applyPlayBillingPurchase(purchase)
    }
    val playBillingStatus: StateFlow<PlayBillingStatus> = billingManager.status

    val financialSummary: StateFlow<FinancialSummary?> = combine(
        activeProject,
        materialsState,
        updatesState,
        tasksState,
        expensesState
    ) { project, matState, updState, tskState, expState ->
        if (project == null) return@combine null
        val mats = (matState as? UiState.Success)?.data.orEmpty()
        val upds = (updState as? UiState.Success)?.data.orEmpty()
        val tasks = (tskState as? UiState.Success)?.data.orEmpty()
        val exps = (expState as? UiState.Success)?.data.orEmpty()
        FinancialCalculator.calculate(project, mats, upds, tasks, exps)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    init {
        ensureInitialProfile()
        observeRealTimeNotifications()
        observeMemberSync()
        viewModelScope.launch {
            monetizationConfig.collect { cfg ->
                billingManager.connectAndQuery(
                    signUpSku = cfg?.signUpFeeProductId ?: "fliptrack_contractor_signup_fee",
                    monthlySku = cfg?.monthlySubscriptionProductId ?: "fliptrack_contractor_monthly",
                    extraInAppSkus = listOf(cfg?.managedRetainerProductId ?: "fliptrack_managed_retainer"),
                    extraSubsSkus = listOf(
                        cfg?.investorStarterProductId ?: "fliptrack_investor_starter_monthly",
                        cfg?.partnerCopilotProductId ?: "fliptrack_partner_copilot_monthly"
                    )
                )
            }
        }
    }

    override fun onCleared() {
        billingManager.endConnection()
        super.onCleared()
    }

    private fun ensureInitialProfile() {
        viewModelScope.launch {
            if (userProfile.value == null) {
                repository.upsertUserProfile(
                    displayName = initialDisplayName.ifBlank { "Project Buddy Pro" },
                    email = initialEmail,
                    preferredRole = TeamRole.OWNER
                )
            }
        }
    }

    private fun observeRealTimeNotifications() {
        viewModelScope.launch {
            updatesState.collect { state ->
                val proj = activeProject.value ?: return@collect
                if (state is UiState.Success) {
                    val currentIds = state.data.map { it.id }.toSet()
                    if (updatesInitializedForProject != proj.id) {
                        knownUpdateIds = currentIds
                        updatesInitializedForProject = proj.id
                    } else {
                        val added = state.data.filter { it.id !in knownUpdateIds && it.authorId != currentUserId }
                        added.forEach { upd ->
                            val title = "${proj.title} • ${upd.tradeCategory}"
                            val body = "${upd.authorName}: ${upd.doneToday}"
                            pushAlert(upd.id, title, body, "Update")
                        }
                        knownUpdateIds = currentIds
                    }
                }
            }
        }
        viewModelScope.launch {
            photosState.collect { state ->
                val proj = activeProject.value ?: return@collect
                if (state is UiState.Success) {
                    val currentIds = state.data.map { it.id }.toSet()
                    if (photosInitializedForProject != proj.id) {
                        knownPhotoIds = currentIds
                        photosInitializedForProject = proj.id
                    } else {
                        val added = state.data.filter { it.id !in knownPhotoIds && it.authorId != currentUserId }
                        added.forEach { photo ->
                            val title = "${proj.title} • New Site Photo"
                            val body = "${photo.authorName} uploaded a ${PhotoTag.fromRaw(photo.tag).label} photo"
                            pushAlert(photo.id, title, body, "Photo")
                        }
                        knownPhotoIds = currentIds
                    }
                }
            }
        }
    }

    private fun observeMemberSync() {
        viewModelScope.launch {
            var lastSyncedMembers: Pair<String, Int>? = null
            activeProject.collect { project ->
                if (project != null && (project.ownerId == currentUserId || project.roleFor(currentUserId) == TeamRole.PARTNER)) {
                    val key = project.id to project.memberUids.size
                    if (lastSyncedMembers != key && project.memberUids.size > 1) {
                        lastSyncedMembers = key
                        repository.syncMemberUidsToSubcollections(project)
                    }
                }
            }
        }
    }

    private fun pushAlert(id: String, title: String, body: String, category: String) {
        val alert = InAppAlert(id = id, title = title, body = body, category = category)
        _liveAlerts.value = (listOf(alert) + _liveAlerts.value).take(25)
        notificationManager.notifyProjectUpdate(title, body, id.hashCode())
    }

    fun selectProject(projectId: String) {
        _selectedProjectId.value = projectId
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun clearAlerts() {
        _liveAlerts.value = emptyList()
    }

    fun hasNotificationPermission(): Boolean = notificationManager.hasNotificationPermission()

    fun currentDisplayName(): String =
        userProfile.value?.displayName?.takeIf { it.isNotBlank() }
            ?: initialDisplayName.ifBlank { "Team Member" }

    fun currentRoleInActiveProject(): TeamRole {
        val proj = activeProject.value
        return if (proj != null) proj.roleFor(currentUserId) else TeamRole.fromRaw(userProfile.value?.preferredRole)
    }

    // --- Actions ---
    fun saveProfileRole(name: String, role: TeamRole) {
        viewModelScope.launch {
            repository.upsertUserProfile(name, initialEmail, role)
                .onSuccess { _actionMessage.value = "Updated profile role to ${role.label}" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to update profile" }
        }
    }

    fun createProject(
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
    ) {
        viewModelScope.launch {
            repository.createProject(
                title = title,
                address = address,
                cityStateZip = cityStateZip,
                propertySector = propertySector,
                projectScale = projectScale,
                unitCount = unitCount,
                phase = phase,
                mlsNumber = mlsNumber,
                mlsSource = mlsSource,
                listPrice = listPrice,
                sqft = sqft,
                beds = beds,
                baths = baths,
                yearBuilt = yearBuilt,
                lotSqft = lotSqft,
                daysOnMarket = daysOnMarket,
                purchasePrice = purchasePrice,
                closingCosts = closingCosts,
                rehabBudget = rehabBudget,
                arvEstimate = arvEstimate,
                holdingMonths = holdingMonths,
                monthlyHoldingCost = monthlyHoldingCost,
                sellingCostPct = sellingCostPct,
                cashInvested = cashInvested,
                financedAmount = financedAmount,
                interestRatePct = interestRatePct,
                investorEmail = investorEmail,
                autoReportCadence = autoReportCadence,
                notes = notes
            ).onSuccess { newId ->
                _selectedProjectId.value = newId
                _actionMessage.value = "Project '$title' created. Share your invite code with your team!"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not create project."
            }
        }
    }

    fun updateActiveProject(updates: Map<String, Any>, successMsg: String = "Project updated") {
        val proj = activeProject.value ?: return
        viewModelScope.launch {
            repository.updateProjectDetails(proj.id, updates)
                .onSuccess { _actionMessage.value = successMsg }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to update project" }
        }
    }

    fun joinProjectByCode(code: String, role: TeamRole) {
        viewModelScope.launch {
            repository.joinProjectByCode(code, role)
                .onSuccess { joinedId ->
                    _selectedProjectId.value = joinedId
                    _actionMessage.value = "Joined project as ${role.label}!"
                }
                .onFailure {
                    _actionMessage.value = it.localizedMessage ?: "Unable to join project with that code."
                }
        }
    }

    fun lookupAddress(query: String) {
        viewModelScope.launch {
            _isMlsBusy.value = true
            mlsClient.lookupAddress(query)
                .onSuccess { _addressResults.value = it }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Address lookup failed" }
            _isMlsBusy.value = false
        }
    }

    fun clearAddressResults() {
        _addressResults.value = emptyList()
    }

    fun pullFromResoMls(
        endpointUrl: String,
        bearerToken: String,
        mlsNumber: String,
        onPulled: (MlsPullResult) -> Unit
    ) {
        viewModelScope.launch {
            _isMlsBusy.value = true
            mlsClient.pullFromResoMls(endpointUrl, bearerToken, mlsNumber)
                .onSuccess { result ->
                    onPulled(result)
                    _actionMessage.value = "Pulled MLS #${result.mlsNumber} successfully"
                }
                .onFailure {
                    _actionMessage.value = it.localizedMessage ?: "MLS pull failed"
                }
            _isMlsBusy.value = false
        }
    }

    fun buildExternalListingUrl(portal: String, query: String): String =
        mlsClient.buildExternalListingUrl(portal, query)

    fun postDailyUpdate(
        tradeCategory: String,
        doneToday: String,
        plannedTomorrow: String,
        blocker: String,
        laborCost: Double,
        photoBase64: String?
    ) {
        val proj = activeProject.value ?: return
        viewModelScope.launch {
            repository.addDailyUpdate(
                project = proj,
                authorName = currentDisplayName(),
                authorRole = currentRoleInActiveProject(),
                tradeCategory = tradeCategory,
                doneToday = doneToday,
                plannedTomorrow = plannedTomorrow,
                blocker = blocker,
                laborCost = laborCost,
                photoBase64 = photoBase64
            ).onSuccess {
                _actionMessage.value = "Posted today/tomorrow update"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to post update"
            }
        }
    }

    fun addTask(
        title: String,
        phase: FlipPhase,
        assigneeName: String,
        assigneeRole: TeamRole,
        status: TaskStatus,
        dueLabel: String,
        estimatedCost: Double
    ) {
        val proj = activeProject.value ?: return
        viewModelScope.launch {
            repository.addTask(proj, title, phase, assigneeName, assigneeRole, status, dueLabel, estimatedCost)
                .onSuccess { _actionMessage.value = "Task added" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to add task" }
        }
    }

    fun cycleTaskStatus(task: FlipTask) {
        val proj = activeProject.value ?: return
        val next = when (TaskStatus.fromRaw(task.status)) {
            TaskStatus.TODO -> TaskStatus.TODAY
            TaskStatus.TODAY -> TaskStatus.TOMORROW
            TaskStatus.TOMORROW -> TaskStatus.DONE
            TaskStatus.BLOCKED -> TaskStatus.TODAY
            TaskStatus.DONE -> TaskStatus.TODO
        }
        viewModelScope.launch {
            repository.updateTaskStatus(proj.id, task.id, next)
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to update task" }
        }
    }

    fun setTaskStatus(task: FlipTask, status: TaskStatus) {
        val proj = activeProject.value ?: return
        viewModelScope.launch {
            repository.updateTaskStatus(proj.id, task.id, status)
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to update task" }
        }
    }

    fun addMaterialFromTemplate(template: CatalogMaterialTemplate, customQty: Double? = null) {
        val proj = activeProject.value ?: return
        val bestRetailer = listOf(
            Retailer.AMAZON to template.amazonEst,
            Retailer.EBAY to template.ebayEst,
            Retailer.HOME_DEPOT to template.homeDepotEst,
            Retailer.LOWES to template.lowesEst
        ).minByOrNull { it.second }?.first ?: Retailer.HOME_DEPOT

        viewModelScope.launch {
            repository.addMaterialItem(
                project = proj,
                name = template.name,
                category = template.category,
                quantity = customQty ?: template.defaultQty,
                unit = template.unit,
                amazonPrice = template.amazonEst,
                ebayPrice = template.ebayEst,
                homeDepotPrice = template.homeDepotEst,
                lowesPrice = template.lowesEst,
                selectedRetailer = bestRetailer,
                actualUnitCost = 0.0,
                notes = "Baseline multi-retailer estimate — tap store links to confirm live cart price."
            ).onSuccess {
                _actionMessage.value = "Added ${template.name}"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not add material"
            }
        }
    }

    fun addCustomMaterial(
        name: String,
        category: String,
        quantity: Double,
        unit: String,
        amazonPrice: Double,
        ebayPrice: Double,
        homeDepotPrice: Double,
        lowesPrice: Double,
        selectedRetailer: Retailer,
        notes: String
    ) {
        val proj = activeProject.value ?: return
        viewModelScope.launch {
            repository.addMaterialItem(
                project = proj,
                name = name,
                category = category,
                quantity = quantity,
                unit = unit,
                amazonPrice = amazonPrice,
                ebayPrice = ebayPrice,
                homeDepotPrice = homeDepotPrice,
                lowesPrice = lowesPrice,
                selectedRetailer = selectedRetailer,
                actualUnitCost = 0.0,
                notes = notes
            ).onSuccess {
                _actionMessage.value = "Material saved"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not add material"
            }
        }
    }

    fun updateMaterialStatus(material: MaterialItem, status: MaterialStatus) {
        val proj = activeProject.value ?: return
        viewModelScope.launch {
            repository.updateMaterial(proj.id, material.id, status = status)
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Could not update status" }
        }
    }

    fun updateMaterialRetailerQuotes(
        material: MaterialItem,
        amazonPrice: Double,
        ebayPrice: Double,
        homeDepotPrice: Double,
        lowesPrice: Double,
        selectedRetailer: Retailer,
        actualUnitCost: Double
    ) {
        val proj = activeProject.value ?: return
        viewModelScope.launch {
            repository.updateMaterial(
                projectId = proj.id,
                materialId = material.id,
                selectedRetailer = selectedRetailer,
                amazonPrice = amazonPrice,
                ebayPrice = ebayPrice,
                homeDepotPrice = homeDepotPrice,
                lowesPrice = lowesPrice,
                actualUnitCost = actualUnitCost
            ).onSuccess {
                _actionMessage.value = "Updated pricing for ${material.name}"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not update pricing"
            }
        }
    }

    fun uploadProjectPhoto(caption: String, phase: FlipPhase, tag: PhotoTag, imageBase64: String) {
        val proj = activeProject.value ?: return
        viewModelScope.launch {
            repository.addProjectPhoto(
                project = proj,
                authorName = currentDisplayName(),
                caption = caption,
                phase = phase,
                tag = tag,
                imageBase64 = imageBase64
            ).onSuccess {
                _actionMessage.value = "Photo synced to project gallery"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Photo upload failed"
            }
        }
    }

    fun saveFloorPlanScan(
        levelName: String,
        ceilingHeightFt: Double,
        rooms: List<FloorPlanRoom>,
        blueprintBase64: String?
    ) {
        val proj = activeProject.value ?: return
        viewModelScope.launch {
            repository.saveFloorPlanScan(proj, levelName, ceilingHeightFt, rooms, blueprintBase64)
                .onSuccess { _actionMessage.value = "Floor plan '$levelName' saved & synced" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to save floor plan" }
        }
    }

    fun generateTakeoffMaterials(plan: FloorPlanScan) {
        val proj = activeProject.value ?: return
        val templates = RetailerCatalog.generateTakeoffFromFloorPlan(plan)
        viewModelScope.launch {
            var count = 0
            templates.forEach { t ->
                val best = listOf(
                    Retailer.AMAZON to t.amazonEst,
                    Retailer.EBAY to t.ebayEst,
                    Retailer.HOME_DEPOT to t.homeDepotEst,
                    Retailer.LOWES to t.lowesEst
                ).minByOrNull { it.second }?.first ?: Retailer.HOME_DEPOT
                val res = repository.addMaterialItem(
                    project = proj,
                    name = t.name,
                    category = t.category,
                    quantity = t.defaultQty,
                    unit = t.unit,
                    amazonPrice = t.amazonEst,
                    ebayPrice = t.ebayEst,
                    homeDepotPrice = t.homeDepotEst,
                    lowesPrice = t.lowesEst,
                    selectedRetailer = best,
                    actualUnitCost = 0.0,
                    notes = "Auto-calculated from ${plan.name} floor plan scan (${plan.totalSqft.toInt()} sq ft)."
                )
                if (res.isSuccess) count++
            }
            _actionMessage.value = "Generated $count material takeoff items from ${plan.name}!"
        }
    }

    fun buildInvestorReport(): String? {
        val proj = activeProject.value ?: return null
        val summary = financialSummary.value ?: return null
        val tasks = (tasksState.value as? UiState.Success)?.data.orEmpty()
        val updates = (updatesState.value as? UiState.Success)?.data.orEmpty()
        val mats = (materialsState.value as? UiState.Success)?.data.orEmpty()
        val photos = (photosState.value as? UiState.Success)?.data.orEmpty()
        val exps = (expensesState.value as? UiState.Success)?.data.orEmpty()
        return FinancialCalculator.buildInvestorReportText(proj, summary, tasks, updates, mats, photos.size, exps)
    }

    fun buildAccountingCsv(): String? {
        val proj = activeProject.value ?: return null
        val exps = (expensesState.value as? UiState.Success)?.data.orEmpty()
        return FinancialCalculator.buildAccountingCsvReport(proj, exps, financialSummary.value)
    }

    // --- Paint Colors & Finishes ---
    fun addFinishSpec(
        category: FinishCategory,
        room: String,
        brand: String,
        productName: String,
        colorCode: String,
        hexColor: String,
        sheenOrFinish: String,
        notes: String
    ) {
        val proj = activeProject.value ?: return
        viewModelScope.launch {
            repository.addFinishSpec(
                project = proj,
                category = category,
                room = room,
                brand = brand,
                productName = productName,
                colorCode = colorCode,
                hexColor = hexColor,
                sheenOrFinish = sheenOrFinish,
                notes = notes
            ).onSuccess {
                _actionMessage.value = "Saved ${productName.trim()} for ${room.trim()}"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to save finish"
            }
        }
    }

    fun deleteFinishSpec(finishId: String) {
        val proj = activeProject.value ?: return
        viewModelScope.launch {
            repository.deleteFinishSpec(proj.id, finishId)
                .onSuccess { _actionMessage.value = "Removed finish spec" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to remove finish" }
        }
    }

    fun buildBuyerRenterFinishesReport(recipientType: String = "Buyer / Renter"): String? {
        val proj = activeProject.value ?: return null
        val finishes = (finishesState.value as? UiState.Success)?.data.orEmpty()
        return buildString {
            appendLine("${proj.title} — Paint Colors & Finishes Spec Sheet ($recipientType)")
            appendLine("Property: ${proj.address}${if (proj.cityStateZip.isNotBlank()) ", ${proj.cityStateZip}" else ""}")
            appendLine("Prepared by: ${currentDisplayName()}")
            appendLine()
            if (finishes.isEmpty()) {
                appendLine("No paint colors or finishes logged yet.")
            } else {
                finishes.groupBy { it.room.ifBlank { "General" } }.forEach { (room, items) ->
                    appendLine("=== $room ===")
                    items.forEach { item ->
                        append("• ${item.categoryEnum().label}: ${item.brand} ${item.productName}")
                        if (item.colorCode.isNotBlank()) append(" (${item.colorCode})")
                        if (item.sheenOrFinish.isNotBlank()) append(" — Sheen/Finish: ${item.sheenOrFinish}")
                        if (item.hexColor.isNotBlank() && item.categoryEnum() == FinishCategory.PAINT) {
                            append(" [Hex ${item.hexColor}]")
                        }
                        appendLine()
                        if (item.notes.isNotBlank()) {
                            appendLine("  Notes: ${item.notes}")
                        }
                    }
                    appendLine()
                }
            }
            appendLine("Keep this sheet for future touch-ups, warranty claims, and maintenance.")
        }
    }

    // --- Firebase AI Logic: Listing Assistant, Renovation Visualizer & Virtual Staging ---
    fun generateListingWriteUp(
        selectedPhotoBitmaps: List<Bitmap>,
        audienceTone: String,
        extraNotes: String
    ) {
        val proj = activeProject.value ?: return
        val tasks = (tasksState.value as? UiState.Success)?.data.orEmpty()
        val updates = (updatesState.value as? UiState.Success)?.data.orEmpty()
        val mats = (materialsState.value as? UiState.Success)?.data.orEmpty()
        val finishes = (finishesState.value as? UiState.Success)?.data.orEmpty()

        listingJob?.cancel()
        listingJob = viewModelScope.launch {
            aiRepository.streamListingWriteUp(
                project = proj,
                tasks = tasks,
                updates = updates,
                materials = mats,
                finishes = finishes,
                photos = selectedPhotoBitmaps,
                audienceTone = audienceTone,
                extraNotes = extraNotes
            ).collect { state ->
                _aiListingState.value = state
            }
        }
    }

    fun saveListingWriteUpToProject(title: String, text: String) {
        val proj = activeProject.value ?: return
        if (text.isBlank()) return
        viewModelScope.launch {
            repository.saveAiDesignResult(
                project = proj,
                authorName = currentDisplayName(),
                designType = AiDesignType.LISTING_COPY,
                title = title.ifBlank { "${proj.title} Listing Draft" },
                promptUsed = "Generated from photos & completed scope of work",
                generatedText = text,
                inputImageBase64 = null,
                outputImageBase64 = null
            ).onSuccess {
                _actionMessage.value = "Listing write-up saved to project!"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to save listing draft"
            }
        }
    }

    fun generateAiRenovationOrStaging(
        inputBitmap: Bitmap,
        designType: AiDesignType,
        instruction: String
    ) {
        if (instruction.isBlank()) {
            _aiImageState.value = AiImageState.Error("Describe the renovation updates or staging style you want to preview.")
            return
        }
        val proj = activeProject.value
        val finishes = (finishesState.value as? UiState.Success)?.data.orEmpty()
        imageJob?.cancel()
        imageJob = viewModelScope.launch {
            _aiImageState.value = AiImageState.Loading
            aiRepository.generateRenovationOrStagingImage(
                inputBitmap = inputBitmap,
                designType = designType,
                instruction = instruction,
                finishes = finishes,
                sectorLabel = proj?.sectorEnum()?.label ?: "Residential",
                scaleLabel = proj?.scaleEnum()?.label ?: "Renovation"
            ).onSuccess { outputBmp ->
                _aiImageState.value = AiImageState.Success(
                    designType = designType,
                    inputBitmap = inputBitmap,
                    outputBitmap = outputBmp,
                    promptUsed = instruction
                )
            }.onFailure { err ->
                _aiImageState.value = AiImageState.Error(err.localizedMessage ?: "AI image generation failed.")
            }
        }
    }

    fun saveAiImageDesign(
        designType: AiDesignType,
        title: String,
        promptUsed: String,
        inputBitmap: Bitmap,
        outputBitmap: Bitmap,
        alsoAddToGallery: Boolean
    ) {
        val proj = activeProject.value ?: return
        viewModelScope.launch {
            val inputB64 = FloorPlanProcessor.compressBitmapToBase64(inputBitmap, maxDimensionPx = 640, maxByteSize = 150_000)
            val outputB64 = FloorPlanProcessor.compressBitmapToBase64(outputBitmap, maxDimensionPx = 768, maxByteSize = 190_000)
            repository.saveAiDesignResult(
                project = proj,
                authorName = currentDisplayName(),
                designType = designType,
                title = title.ifBlank { designType.label },
                promptUsed = promptUsed,
                generatedText = null,
                inputImageBase64 = inputB64,
                outputImageBase64 = outputB64
            ).onSuccess {
                if (alsoAddToGallery) {
                    repository.addProjectPhoto(
                        project = proj,
                        authorName = currentDisplayName(),
                        caption = "${designType.label}: ${promptUsed.take(120)}",
                        phase = proj.phaseEnum(),
                        tag = PhotoTag.AFTER,
                        imageBase64 = outputB64
                    )
                }
                _actionMessage.value = if (alsoAddToGallery) {
                    "Saved AI preview & added to Project Photos!"
                } else {
                    "Saved AI design preview!"
                }
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not save AI design"
            }
        }
    }

    fun resetAiImageState() {
        _aiImageState.value = AiImageState.Idle
    }

    // --- Contractor Hub & Backend Monetization Controls ---
    fun isMonetizationAdmin(): Boolean {
        val cfg = monetizationConfig.value
        val emailMatch = initialEmail.equals("reosbpo@gmail.com", ignoreCase = true)
        return emailMatch || cfg == null || currentUserId in cfg.adminUids
    }

    fun saveMonetizationConfig(
        signUpFeeEnabled: Boolean,
        signUpFeeAmountUsd: Double,
        signUpFeeProductId: String,
        monthlySubscriptionEnabled: Boolean,
        monthlySubscriptionAmountUsd: Double,
        monthlySubscriptionProductId: String,
        requirePaymentForProfilePublish: Boolean,
        billingNotes: String,
        investorStarterEnabled: Boolean = monetizationConfig.value?.investorStarterEnabled ?: true,
        investorStarterMonthlyUsd: Double = monetizationConfig.value?.investorStarterMonthlyUsd ?: 49.0,
        investorStarterProductId: String = monetizationConfig.value?.investorStarterProductId ?: "fliptrack_investor_starter_monthly",
        partnerCopilotEnabled: Boolean = monetizationConfig.value?.partnerCopilotEnabled ?: true,
        partnerCopilotMonthlyUsd: Double = monetizationConfig.value?.partnerCopilotMonthlyUsd ?: 149.0,
        partnerCopilotProductId: String = monetizationConfig.value?.partnerCopilotProductId ?: "fliptrack_partner_copilot_monthly",
        managedPartnershipEnabled: Boolean = monetizationConfig.value?.managedPartnershipEnabled ?: true,
        managedSetupRetainerUsd: Double = monetizationConfig.value?.managedSetupRetainerUsd ?: 950.0,
        managedRetainerProductId: String = monetizationConfig.value?.managedRetainerProductId ?: "fliptrack_managed_retainer",
        managedFeePercentOfRehab: Double = monetizationConfig.value?.managedFeePercentOfRehab ?: 10.0,
        managedMonthlyOversightUsd: Double = monetizationConfig.value?.managedMonthlyOversightUsd ?: 495.0,
        managedProfitSplitPct: Double = monetizationConfig.value?.managedProfitSplitPct ?: 20.0
    ) {
        viewModelScope.launch {
            repository.saveMonetizationConfig(
                signUpFeeEnabled = signUpFeeEnabled,
                signUpFeeAmountUsd = signUpFeeAmountUsd,
                signUpFeeProductId = signUpFeeProductId,
                monthlySubscriptionEnabled = monthlySubscriptionEnabled,
                monthlySubscriptionAmountUsd = monthlySubscriptionAmountUsd,
                monthlySubscriptionProductId = monthlySubscriptionProductId,
                requirePaymentForProfilePublish = requirePaymentForProfilePublish,
                billingNotes = billingNotes,
                updatedByEmail = initialEmail,
                investorStarterEnabled = investorStarterEnabled,
                investorStarterMonthlyUsd = investorStarterMonthlyUsd,
                investorStarterProductId = investorStarterProductId,
                partnerCopilotEnabled = partnerCopilotEnabled,
                partnerCopilotMonthlyUsd = partnerCopilotMonthlyUsd,
                partnerCopilotProductId = partnerCopilotProductId,
                managedPartnershipEnabled = managedPartnershipEnabled,
                managedSetupRetainerUsd = managedSetupRetainerUsd,
                managedRetainerProductId = managedRetainerProductId,
                managedFeePercentOfRehab = managedFeePercentOfRehab,
                managedMonthlyOversightUsd = managedMonthlyOversightUsd,
                managedProfitSplitPct = managedProfitSplitPct
            ).onSuccess {
                _actionMessage.value = "Updated backend fee & subscription controls!"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not update backend controls"
            }
        }
    }

    fun saveContractorProfile(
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
        publishRequested: Boolean,
        billingPlanSelected: BillingPlanOption,
        cashAppTag: String = "",
        venmoHandle: String = "",
        paypalMeHandle: String = "",
        zelleContact: String = "",
        customPaymentUrl: String = ""
    ) {
        val cfg = monetizationConfig.value
        val existing = ownContractorProfile.value
        val signUpRequired = (cfg?.signUpFeeEnabled == true) && (cfg.requirePaymentForProfilePublish)
        val monthlyRequired = (cfg?.monthlySubscriptionEnabled == true) && (cfg.requirePaymentForProfilePublish)
        val signUpPaid = existing?.signUpFeePaid == true
        val subActive = existing?.subscriptionActive == true

        val canPublish = !publishRequested || ((!signUpRequired || signUpPaid) && (!monthlyRequired || subActive))
        val effectivePublish = publishRequested && canPublish

        viewModelScope.launch {
            repository.saveContractorProfile(
                businessName = businessName,
                contactName = contactName,
                phone = phone,
                email = email,
                serviceArea = serviceArea,
                yearsExperience = yearsExperience,
                skills = skills,
                licenses = licenses,
                licenseDocBase64 = licenseDocBase64 ?: existing?.licenseDocBase64,
                bio = bio,
                rateInfo = rateInfo,
                published = effectivePublish,
                billingPlanSelected = billingPlanSelected,
                signUpFeePaid = signUpPaid,
                subscriptionActive = subActive,
                lastBillingTxRef = existing?.lastBillingTxRef.orEmpty(),
                cashAppTag = cashAppTag,
                venmoHandle = venmoHandle,
                paypalMeHandle = paypalMeHandle,
                zelleContact = zelleContact,
                customPaymentUrl = customPaymentUrl
            ).onSuccess {
                _actionMessage.value = if (publishRequested && !canPublish) {
                    "Profile saved as Draft. Complete active Play Billing fee/subscription below to publish."
                } else if (effectivePublish) {
                    "Contractor profile published to Project Buddy directory!"
                } else {
                    "Contractor profile & payment platforms saved."
                }
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to save contractor profile"
            }
        }
    }

    // --- Contractor CRM: Customer Contacts, Estimates -> Invoice Conversion & Payment Collection ---
    fun saveContractorCustomer(
        customerId: String?,
        fullName: String,
        companyName: String,
        phone: String,
        email: String,
        propertyAddress: String,
        cityStateZip: String,
        projectSector: PropertySector,
        notes: String
    ) {
        viewModelScope.launch {
            repository.saveContractorCustomer(
                customerId = customerId,
                fullName = fullName,
                companyName = companyName,
                phone = phone,
                email = email,
                propertyAddress = propertyAddress,
                cityStateZip = cityStateZip,
                projectSector = projectSector,
                notes = notes
            ).onSuccess {
                _actionMessage.value = if (customerId == null) "Customer added: $fullName" else "Updated customer: $fullName"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not save customer contact"
            }
        }
    }

    fun deleteContractorCustomer(customerId: String) {
        viewModelScope.launch {
            repository.deleteContractorCustomer(customerId)
                .onSuccess { _actionMessage.value = "Customer deleted" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Could not delete customer" }
        }
    }

    fun saveContractorEstimate(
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
    ) {
        viewModelScope.launch {
            repository.saveContractorEstimate(
                estimateId = estimateId,
                customerId = customerId,
                customerName = customerName,
                customerPhone = customerPhone,
                customerEmail = customerEmail,
                propertyAddress = propertyAddress,
                title = title,
                propertySector = propertySector,
                items = items,
                taxPct = taxPct,
                discountUsd = discountUsd,
                validUntilLabel = validUntilLabel,
                notes = notes,
                status = status
            ).onSuccess {
                _actionMessage.value = "Estimate saved for $customerName"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to save estimate"
            }
        }
    }

    fun updateContractorEstimateStatus(estimateId: String, status: ContractorEstimateStatus) {
        viewModelScope.launch {
            repository.updateContractorEstimateStatus(estimateId, status)
                .onSuccess { _actionMessage.value = "Estimate marked ${status.label}" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to update status" }
        }
    }

    fun deleteContractorEstimate(estimateId: String) {
        viewModelScope.launch {
            repository.deleteContractorEstimate(estimateId)
                .onSuccess { _actionMessage.value = "Estimate deleted" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to delete estimate" }
        }
    }

    fun convertEstimateToInvoice(estimate: ContractorEstimate, dueDateLabel: String = "Due Upon Receipt") {
        viewModelScope.launch {
            repository.convertEstimateToInvoice(
                estimate = estimate,
                profile = ownContractorProfile.value,
                dueDateLabel = dueDateLabel
            ).onSuccess {
                _actionMessage.value = "Converted '${estimate.title}' into an Invoice with your payment links!"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not convert estimate to invoice"
            }
        }
    }

    fun saveContractorInvoice(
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
        notes: String
    ) {
        viewModelScope.launch {
            repository.saveContractorInvoice(
                customerId = customerId,
                customerName = customerName,
                customerPhone = customerPhone,
                customerEmail = customerEmail,
                propertyAddress = propertyAddress,
                title = title,
                propertySector = propertySector,
                items = items,
                taxPct = taxPct,
                discountUsd = discountUsd,
                dueDateLabel = dueDateLabel,
                notes = notes,
                profile = ownContractorProfile.value
            ).onSuccess {
                _actionMessage.value = "Invoice created for $customerName"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to create invoice"
            }
        }
    }

    fun recordInvoicePayment(invoice: ContractorInvoice, newTotalAmountPaid: Double) {
        viewModelScope.launch {
            repository.recordInvoicePayment(
                invoice = invoice,
                newTotalAmountPaid = newTotalAmountPaid,
                profile = ownContractorProfile.value
            ).onSuccess {
                _actionMessage.value = "Payment recorded on ${invoice.invoiceNumber}"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not record payment"
            }
        }
    }

    fun deleteContractorInvoice(invoiceId: String) {
        viewModelScope.launch {
            repository.deleteContractorInvoice(invoiceId)
                .onSuccess { _actionMessage.value = "Invoice removed" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Could not delete invoice" }
        }
    }

    fun buildShareableContractorEstimateText(est: ContractorEstimate): String {
        val biz = ownContractorProfile.value?.businessName?.ifBlank { currentDisplayName() } ?: currentDisplayName()
        return buildString {
            appendLine("PROJECT BUDDY ESTIMATE — ${est.title}")
            appendLine("From: $biz")
            appendLine("Client: ${est.customerName}")
            if (est.propertyAddress.isNotBlank()) appendLine("Site: ${est.propertyAddress}")
            appendLine("Sector: ${est.sectorEnum().label} • Status: ${est.statusEnum().label}")
            if (est.validUntilLabel.isNotBlank()) appendLine("Valid: ${est.validUntilLabel}")
            appendLine()
            appendLine("SCOPE OF WORK:")
            est.parsedItems().forEach { item ->
                appendLine("• ${item.description} (${item.quantity} ${item.unit} @ ${ContractorPaymentHelper.formatUsd(item.unitPrice)}) = ${ContractorPaymentHelper.formatUsd(item.lineTotal())}")
            }
            appendLine()
            appendLine("Subtotal: ${ContractorPaymentHelper.formatUsd(est.subtotal)}")
            if (est.discountUsd > 0) appendLine("Discount: -${ContractorPaymentHelper.formatUsd(est.discountUsd)}")
            if (est.taxAmount > 0) appendLine("Tax (${est.taxPct}%): ${ContractorPaymentHelper.formatUsd(est.taxAmount)}")
            appendLine("TOTAL ESTIMATE: ${ContractorPaymentHelper.formatUsd(est.totalAmount)}")
            if (est.notes.isNotBlank()) {
                appendLine()
                appendLine("Notes: ${est.notes}")
            }
        }
    }

    fun buildShareableContractorInvoiceText(inv: ContractorInvoice): String {
        val profile = ownContractorProfile.value
        val biz = profile?.businessName?.ifBlank { currentDisplayName() } ?: currentDisplayName()
        val cashAppTag = inv.cashAppTag.ifBlank { profile?.cashAppTag.orEmpty() }
        val venmoHandle = inv.venmoHandle.ifBlank { profile?.venmoHandle.orEmpty() }
        val paypalHandle = inv.paypalMeHandle.ifBlank { profile?.paypalMeHandle.orEmpty() }
        val zelle = inv.zelleContact.ifBlank { profile?.zelleContact.orEmpty() }
        val customUrl = inv.customPaymentUrl.ifBlank { profile?.customPaymentUrl.orEmpty() }
        val payAmt = if (inv.balanceDue > 0.0) inv.balanceDue else inv.totalAmount

        return buildString {
            appendLine("INVOICE ${inv.invoiceNumber} — ${inv.title}")
            appendLine("From: $biz")
            appendLine("Bill To: ${inv.customerName}")
            if (inv.propertyAddress.isNotBlank()) appendLine("Property: ${inv.propertyAddress}")
            appendLine("Due: ${inv.dueDateLabel.ifBlank { "Due Upon Receipt" }} • Status: ${inv.statusEnum().label}")
            appendLine()
            appendLine("LINE ITEMS:")
            inv.parsedItems().forEach { item ->
                appendLine("• ${item.description} (${item.quantity} ${item.unit}) = ${ContractorPaymentHelper.formatUsd(item.lineTotal())}")
            }
            appendLine()
            appendLine("Total: ${ContractorPaymentHelper.formatUsd(inv.totalAmount)}")
            if (inv.amountPaid > 0.0) appendLine("Paid: ${ContractorPaymentHelper.formatUsd(inv.amountPaid)}")
            appendLine("BALANCE DUE: ${ContractorPaymentHelper.formatUsd(inv.balanceDue)}")
            val links = buildList {
                if (cashAppTag.isNotBlank()) add("Cash App: ${ContractorPaymentHelper.buildCashAppUrl(cashAppTag, payAmt)}")
                if (venmoHandle.isNotBlank()) add("Venmo: ${ContractorPaymentHelper.buildVenmoUrl(venmoHandle, payAmt, inv.invoiceNumber)}")
                if (paypalHandle.isNotBlank()) add("PayPal: ${ContractorPaymentHelper.buildPayPalUrl(paypalHandle, payAmt)}")
                if (zelle.isNotBlank()) add("Zelle: $zelle")
                if (customUrl.isNotBlank()) add("Pay Online: ${ContractorPaymentHelper.buildNormalizedCustomUrl(customUrl)}")
            }
            if (links.isNotEmpty()) {
                appendLine()
                appendLine("PAY INSTANTLY ONLINE:")
                links.forEach { appendLine("• $it") }
            }
            if (inv.notes.isNotBlank()) {
                appendLine()
                appendLine("Notes: ${inv.notes}")
            }
        }
    }

    // --- Project Estimator (Location, Photo Vision, DIY vs Pro Labor) ---
    fun generateAiProjectEstimate(
        photoBitmap: Bitmap?,
        locationQuery: String,
        sqft: Long,
        condition: ConditionTier,
        extraNotes: String
    ) {
        val proj = activeProject.value
        estimateJob?.cancel()
        estimateJob = viewModelScope.launch {
            aiRepository.generateLocationAndPhotoEstimate(
                photoBitmap = photoBitmap,
                locationQuery = locationQuery,
                sector = proj?.sectorEnum() ?: PropertySector.RESIDENTIAL,
                scale = proj?.scaleEnum() ?: ProjectScale.WHOLE_HOME,
                sqft = sqft,
                condition = condition,
                extraNotes = extraNotes
            ).collect { state ->
                _aiEstimateState.value = state
            }
        }
    }

    fun resetAiEstimateState() {
        _aiEstimateState.value = AiEstimateState.Idle
    }

    fun saveProjectEstimate(
        title: String,
        locationQuery: String,
        regionMultiplier: Double,
        sqft: Long,
        conditionTier: ConditionTier,
        aiObservedSummary: String,
        sourcePhotoBitmap: Bitmap?,
        items: List<EstimateLineItem>,
        estimatedWeeks: Long,
        estimatedArvUplift: Double
    ) {
        val proj = activeProject.value ?: return
        viewModelScope.launch {
            val photoB64 = sourcePhotoBitmap?.let {
                FloorPlanProcessor.compressBitmapToBase64(it, maxDimensionPx = 640, maxByteSize = 150_000)
            }
            repository.saveProjectEstimate(
                project = proj,
                title = title,
                locationQuery = locationQuery,
                regionMultiplier = regionMultiplier,
                sqft = sqft,
                conditionTier = conditionTier,
                aiObservedSummary = aiObservedSummary,
                sourcePhotoBase64 = photoB64,
                items = items,
                estimatedWeeks = estimatedWeeks,
                estimatedArvUplift = estimatedArvUplift
            ).onSuccess {
                _actionMessage.value = "Estimate saved to ${proj.title}!"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not save estimate"
            }
        }
    }

    fun toggleEstimateItemDiy(estimate: ProjectEstimate, itemId: String, useDiy: Boolean) {
        val proj = activeProject.value ?: return
        val updated = estimate.parsedItems().map { item ->
            if (item.id == itemId) item.copy(useDiy = useDiy) else item
        }
        viewModelScope.launch {
            repository.updateEstimateItems(proj.id, estimate.id, updated)
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to update DIY toggle" }
        }
    }

    fun applyEstimateToProjectBudget(selectedTotalCost: Double, estimatedArvUplift: Double) {
        val proj = activeProject.value ?: return
        val newArv = if (proj.arvEstimate > 0.0) proj.arvEstimate else proj.purchasePrice + selectedTotalCost + estimatedArvUplift
        viewModelScope.launch {
            repository.updateProjectDetails(
                proj.id,
                mapOf(
                    "rehabBudget" to selectedTotalCost.coerceAtLeast(0.0),
                    "arvEstimate" to newArv.coerceAtLeast(0.0)
                )
            ).onSuccess {
                _actionMessage.value = "Applied ${FinancialCalculator.formatCurrency(selectedTotalCost)} estimate to ${proj.title} Rehab Budget!"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to update project budget"
            }
        }
    }

    fun pushEstimateItemsToMaterials(items: List<EstimateLineItem>) {
        val proj = activeProject.value ?: return
        viewModelScope.launch {
            var pushed = 0
            items.filter { it.materialCost > 0.0 }.forEach { item ->
                val mat = item.materialCost
                val res = repository.addMaterialItem(
                    project = proj,
                    name = item.title,
                    category = item.category,
                    quantity = 1.0,
                    unit = "package",
                    amazonPrice = mat * 1.03,
                    ebayPrice = mat * 1.02,
                    homeDepotPrice = mat,
                    lowesPrice = mat * 1.01,
                    selectedRetailer = Retailer.HOME_DEPOT,
                    actualUnitCost = mat,
                    notes = "Imported from Project Estimator (${if (item.useDiy) "DIY" else "Pro"} selected)"
                )
                if (res.isSuccess) pushed++
            }
            _actionMessage.value = "Pushed $pushed scope material packages to Materials!"
        }
    }

    fun deleteEstimate(estimateId: String) {
        val proj = activeProject.value ?: return
        viewModelScope.launch {
            repository.deleteEstimate(proj.id, estimateId)
                .onSuccess { _actionMessage.value = "Removed estimate" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Could not delete estimate" }
        }
    }

    // --- Accounting & Expenses Ledger ---
    fun addAccountingExpense(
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
    ) {
        val proj = activeProject.value ?: return
        viewModelScope.launch {
            repository.addAccountingExpense(
                project = proj,
                title = title,
                vendor = vendor,
                category = category,
                amount = amount,
                dateLabel = dateLabel,
                paymentMethod = paymentMethod,
                taxDeductible = taxDeductible,
                paid = paid,
                receiptBase64 = receiptBase64,
                notes = notes
            ).onSuccess {
                _actionMessage.value = "Logged expense: $title"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not log expense"
            }
        }
    }

    fun toggleExpensePaid(expense: AccountingExpense) {
        val proj = activeProject.value ?: return
        viewModelScope.launch {
            repository.toggleExpensePaid(proj.id, expense.id, !expense.paid)
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to update payment flag" }
        }
    }

    fun deleteAccountingExpense(expenseId: String) {
        val proj = activeProject.value ?: return
        viewModelScope.launch {
            repository.deleteAccountingExpense(proj.id, expenseId)
                .onSuccess { _actionMessage.value = "Expense removed" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to delete expense" }
        }
    }

    // --- Partner Platform, Partnership Links, AI Video Tutorials & Managed Flips ---
    fun handleIncomingIntent(intent: Intent?): Boolean {
        val data: Uri = intent?.data ?: return false
        val isPartnerDeepLink = ((data.scheme == "scopeloft" || data.scheme == "fliptrack") && data.host == "partner") ||
            data.path?.contains("/partner") == true
        if (!isPartnerDeepLink) return false

        val ref = data.getQueryParameter("ref")?.trim()?.takeIf { it.isNotBlank() }
        val code = data.getQueryParameter("code")?.trim()?.takeIf { it.isNotBlank() }
        if (ref != null) {
            _activePartnerRefCode.value = ref
            viewModelScope.launch {
                val cur = partnerMembership.value
                repository.ensureOrSavePartnerMembership(
                    tier = cur?.tierEnum() ?: PartnerTier.FREE_PREVIEW,
                    referredByCode = ref,
                    partnershipLinkUsed = data.toString()
                )
            }
        }
        if (code != null) {
            joinProjectByCode(code, TeamRole.PARTNER)
        } else if (ref != null) {
            _actionMessage.value = "Partnership link applied ($ref)!"
        }
        return true
    }

    fun redeemPartnershipLinkInput(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull()
        val refFromUrl = uri?.getQueryParameter("ref")?.takeIf { it.isNotBlank() }
        val projCodeFromUrl = uri?.getQueryParameter("code")?.takeIf { it.isNotBlank() }
        val resolvedRef = refFromUrl ?: trimmed.uppercase().take(40)

        _activePartnerRefCode.value = resolvedRef
        viewModelScope.launch {
            val cur = partnerMembership.value
            repository.ensureOrSavePartnerMembership(
                tier = cur?.tierEnum() ?: PartnerTier.FREE_PREVIEW,
                referredByCode = resolvedRef,
                partnershipLinkUsed = trimmed.take(400)
            ).onSuccess {
                if (projCodeFromUrl != null) {
                    joinProjectByCode(projCodeFromUrl, TeamRole.PARTNER)
                } else {
                    _actionMessage.value = "Partnership link saved ($resolvedRef)!"
                }
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not redeem partnership link"
            }
        }
    }

    fun buildShareablePartnershipLink(): String {
        val myCode = partnerMembership.value?.referralCode?.takeIf { it.isNotBlank() }
            ?: "PARTNER-${currentUserId.take(6).uppercase()}"
        val projCode = activeProject.value?.inviteCode?.takeIf { it.isNotBlank() }
        return buildString {
            append("https://ais-pre-6acmn3oqlo2g2b6457rkrn-226912167790.us-east5.run.app/partner?ref=")
            append(Uri.encode(myCode))
            if (projCode != null) {
                append("&code=").append(Uri.encode(projCode))
            }
        }
    }

    fun togglePartnerJourneyStep(stepId: String) {
        viewModelScope.launch {
            val cur = partnerMembership.value
            val currentSteps = cur?.completedJourneySteps.orEmpty().toMutableList()
            if (stepId in currentSteps) currentSteps.remove(stepId) else currentSteps.add(stepId)
            repository.ensureOrSavePartnerMembership(
                tier = cur?.tierEnum() ?: PartnerTier.FREE_PREVIEW,
                completedJourneySteps = currentSteps
            )
        }
    }

    fun generateAiVideoTutorial(stageTitle: String, topicPrompt: String, lessonId: String? = null) {
        val proj = activeProject.value
        tutorialJob?.cancel()
        tutorialJob = viewModelScope.launch {
            aiRepository.generateAiVideoTutorial(
                stageTitle = stageTitle,
                topicPrompt = topicPrompt,
                project = proj
            ).collect { state ->
                _aiTutorialState.value = state
                if (state is AiTutorialState.Success && !lessonId.isNullOrBlank()) {
                    val cur = partnerMembership.value
                    val lessons = (cur?.completedLessonIds.orEmpty() + lessonId).distinct()
                    repository.ensureOrSavePartnerMembership(
                        tier = cur?.tierEnum() ?: PartnerTier.FREE_PREVIEW,
                        completedLessonIds = lessons
                    )
                }
            }
        }
    }

    fun resetAiTutorialState() {
        _aiTutorialState.value = AiTutorialState.Idle
    }

    fun submitManagedProjectRequest(
        feeModel: ManagedFeeModel,
        location: String,
        contactPhone: String,
        contactEmail: String,
        notes: String
    ) {
        val proj = activeProject.value ?: return
        val cfg = monetizationConfig.value
        val rehab = proj.rehabBudget.coerceAtLeast(0.0)
        val estFee = when (feeModel) {
            ManagedFeeModel.PERCENT_REHAB_10 ->
                maxOf(2500.0, rehab * ((cfg?.managedFeePercentOfRehab ?: 10.0) / 100.0))
            ManagedFeeModel.MONTHLY_495 ->
                (cfg?.managedMonthlyOversightUsd ?: 495.0) * proj.holdingMonths.coerceAtLeast(1L)
            ManagedFeeModel.JV_SPLIT_20 -> {
                val baseProfit = financialSummary.value?.baseScenario?.netProfit ?: 0.0
                (baseProfit * ((cfg?.managedProfitSplitPct ?: 20.0) / 100.0)).coerceAtLeast(0.0)
            }
        }
        val retainer = cfg?.managedSetupRetainerUsd ?: 950.0
        val partnerCode = _activePartnerRefCode.value ?: partnerMembership.value?.referredByCode.orEmpty()

        viewModelScope.launch {
            repository.submitManagedProjectRequest(
                project = proj,
                userName = currentDisplayName(),
                location = location.ifBlank { proj.cityStateZip.ifBlank { proj.address } },
                feeModel = feeModel,
                estimatedMgmtFeeUsd = estFee,
                setupRetainerUsd = retainer,
                partnershipCode = partnerCode,
                contactPhone = contactPhone,
                contactEmail = contactEmail.ifBlank { initialEmail },
                notes = notes
            ).onSuccess { reqId ->
                pendingManagedRequestId = reqId
                _actionMessage.value = "Turnkey Managed Partnership submitted for ${proj.title}!"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to submit managed flip request"
            }
        }
    }

    fun launchPlayBillingCheckout(activity: Activity, productId: String, managedRequestId: String? = null) {
        if (!managedRequestId.isNullOrBlank()) {
            pendingManagedRequestId = managedRequestId
        }
        billingManager.launchPurchase(activity, productId)
            .onFailure { _actionMessage.value = it.localizedMessage ?: "Play Billing unavailable" }
    }

    private fun applyPlayBillingPurchase(purchase: VerifiedPlayPurchase) {
        val cfg = monetizationConfig.value
        val signUpSku = cfg?.signUpFeeProductId ?: "fliptrack_contractor_signup_fee"
        val monthlySku = cfg?.monthlySubscriptionProductId ?: "fliptrack_contractor_monthly"
        val starterSku = cfg?.investorStarterProductId ?: "fliptrack_investor_starter_monthly"
        val copilotSku = cfg?.partnerCopilotProductId ?: "fliptrack_partner_copilot_monthly"
        val retainerSku = cfg?.managedRetainerProductId ?: "fliptrack_managed_retainer"

        // 1. Contractor billing
        if (signUpSku in purchase.productIds || monthlySku in purchase.productIds) {
            val existing = ownContractorProfile.value
            if (existing != null) {
                val signUpPaid = existing.signUpFeePaid || signUpSku in purchase.productIds
                val subActive = existing.subscriptionActive || monthlySku in purchase.productIds
                viewModelScope.launch {
                    repository.saveContractorProfile(
                        businessName = existing.businessName,
                        contactName = existing.contactName,
                        phone = existing.phone,
                        email = existing.email,
                        serviceArea = existing.serviceArea,
                        yearsExperience = existing.yearsExperience.toInt(),
                        skills = existing.skills,
                        licenses = existing.parsedLicenses(),
                        licenseDocBase64 = existing.licenseDocBase64.ifBlank { null },
                        bio = existing.bio,
                        rateInfo = existing.rateInfo,
                        published = true,
                        billingPlanSelected = existing.planEnum(),
                        signUpFeePaid = signUpPaid,
                        subscriptionActive = subActive,
                        lastBillingTxRef = purchase.purchaseToken,
                        cashAppTag = existing.cashAppTag,
                        venmoHandle = existing.venmoHandle,
                        paypalMeHandle = existing.paypalMeHandle,
                        zelleContact = existing.zelleContact,
                        customPaymentUrl = existing.customPaymentUrl
                    ).onSuccess {
                        _actionMessage.value = "Payment verified & contractor profile published!"
                    }.onFailure {
                        _actionMessage.value = it.localizedMessage ?: "Could not apply purchase"
                    }
                }
            }
        }

        // 2. Investor Starter / Partner Co-Pilot Subscription
        if (starterSku in purchase.productIds || copilotSku in purchase.productIds) {
            val newTier = if (copilotSku in purchase.productIds) PartnerTier.COPILOT_PARTNER else PartnerTier.STARTER_ACADEMY
            viewModelScope.launch {
                repository.ensureOrSavePartnerMembership(
                    tier = newTier,
                    playPurchaseToken = purchase.purchaseToken
                ).onSuccess {
                    _actionMessage.value = "${newTier.label} subscription activated!"
                }.onFailure {
                    _actionMessage.value = it.localizedMessage ?: "Could not activate partner tier"
                }
            }
        }

        // 3. Managed Flip Setup Retainer ("We Take the Wheel")
        if (retainerSku in purchase.productIds) {
            viewModelScope.launch {
                repository.ensureOrSavePartnerMembership(
                    tier = PartnerTier.MANAGED_VIP,
                    playPurchaseToken = purchase.purchaseToken
                )
                val targetReqId = pendingManagedRequestId
                    ?: (managedRequestsState.value as? UiState.Success)?.data?.firstOrNull { !it.retainerPaid }?.id
                if (targetReqId != null) {
                    repository.markManagedRetainerPaid(targetReqId, purchase.purchaseToken)
                }
                _actionMessage.value = "Managed Flip setup retainer confirmed! Our team is taking the wheel."
            }
        }
    }

    val contractorGigsState: StateFlow<UiState<List<ContractorGig>>> =
        repository.observeContractorGigs()
            .map<List<ContractorGig>, UiState<List<ContractorGig>>> { UiState.Success(it) }
            .catch { emit(UiState.Error(it.localizedMessage ?: "Failed to load gigs")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val retailerAccountsState: StateFlow<UiState<List<RetailerAccountLink>>> =
        repository.observeRetailerAccounts(currentUserId)
            .map<List<RetailerAccountLink>, UiState<List<RetailerAccountLink>>> { UiState.Success(it) }
            .catch { emit(UiState.Error(it.localizedMessage ?: "Failed to load retailer accounts")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val adminKickbacksState: StateFlow<UiState<List<AdminKickbackRecord>>> =
        repository.observeAdminKickbacks()
            .map<List<AdminKickbackRecord>, UiState<List<AdminKickbackRecord>>> { UiState.Success(it) }
            .catch { emit(UiState.Error(it.localizedMessage ?: "Failed to load kickbacks")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    fun createContractorGig(title: String, description: String, address: String, budget: Double, sector: PropertySector, photoBase64: String) {
        viewModelScope.launch {
            repository.createContractorGig(title, description, address, budget, sector, photoBase64)
                .onSuccess { _actionMessage.value = "Gig posted for manager approval & bid board!" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Could not post gig" }
        }
    }

    fun approveGig(gigId: String, status: String) {
        viewModelScope.launch {
            repository.approveOrUpdateGigStatus(gigId, status, initialEmail)
                .onSuccess { _actionMessage.value = "Gig status updated to $status" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Could not update gig" }
        }
    }

    fun linkRetailerAccount(retailerName: String, accountNumber: String, loginEmail: String) {
        viewModelScope.launch {
            repository.linkRetailerAccount(retailerName, accountNumber, loginEmail)
                .onSuccess { _actionMessage.value = "$retailerName Pro account successfully linked!" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Could not link account" }
        }
    }

    fun recordAdminKickback(retailerName: String, orderNumber: String, projectName: String, orderAmount: Double) {
        viewModelScope.launch {
            repository.recordAdminKickback(retailerName, orderNumber, projectName, orderAmount)
                .onSuccess { _actionMessage.value = "Kickback commission recorded successfully!" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Could not record kickback" }
        }
    }

    fun generateAiCustomerHomepage(businessName: String, serviceArea: String, skills: List<String>, bio: String) {
        viewModelScope.launch {
            val html = """
                <html>
                <body style="font-family: sans-serif; padding: 20px; background: #f9f9f9; color: #333;">
                    <h1 style="color: #1A4B84;">$businessName</h1>
                    <h3>Expert Contractor & Remodeling Services in $serviceArea</h3>
                    <p><strong>Specialties:</strong> ${skills.joinToString(", ")}</p>
                    <p>$bio</p>
                    <hr/>
                    <h4>Customer Update Assistant</h4>
                    <p>Welcome! Our AI Customer Assistant keeps you updated in real time on progress, milestone completions, and material deliveries.</p>
                </body>
                </html>
            """.trimIndent()
            val greeting = "Hello! I am your AI project assistant for $businessName. Ask me any questions about your ongoing project timeline, schedule, or estimates!"
            repository.saveContractorProfileFields(mapOf(
                "aiCustomerLandingPageHtml" to html,
                "aiCustomerAssistantGreeting" to greeting,
                "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
            )).onSuccess {
                _actionMessage.value = "AI Customer Homepage & Assistant successfully generated!"
            }.onFailure {
                _actionMessage.value = "Could not generate homepage: ${it.localizedMessage}"
            }
        }
    }

    private fun unwrapFirestoreErrorOrThrow(error: Throwable, tag: String): String {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w("FlipVM", "Error observing $tag", rootError)
        return rootError.localizedMessage ?: "Failed to load $tag"
    }
}
