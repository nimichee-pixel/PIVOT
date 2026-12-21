package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PivotAdminScreen(
    onLogout: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(AdminTab.KAVI_FEED) }

    var kaviLogs by remember {
        mutableStateOf(
            mutableListOf(
                KaviLogEntry("k_1", "10:48 AM", "Vendor Enrollment", "Automatically enrolled Realtor Nina with Clear Capital & ServiceLink portals.", false),
                KaviLogEntry("k_2", "10:15 AM", "Order Auto-Accept", "Claimed GroundWorks exterior BPO ($75) for Silver Spring, MD territory.", false),
                KaviLogEntry("k_3", "09:30 AM", "Subscription Processing", "Processed Founder Comp ($0/mo) tier for Founder Realtor Nina via code FOUNDER100.", false),
                KaviLogEntry("k_4", "Yesterday", "Payout Tracking", "Dispatched weekly inspector payouts ($1,450.00 total) to ledger.", false)
            )
        )
    }

    var runnersList by remember {
        mutableStateOf(
            mutableListOf(
                Pair("Marcus Vance", "marcus.runner@pivot.app"),
                Pair("Devon Miller", "devon.runner@pivot.app")
            )
        )
    }

    var compRealtorsList by remember {
        mutableStateOf(
            mutableListOf(
                Pair("Nina (Founder)", "nina@reosbpo.com"),
                Pair("Sarah Jenkins", "sarah@jenkinsrealty.com")
            )
        )
    }

    var showInviteRunnerDialog by remember { mutableStateOf(false) }
    var showAddCompRealtorDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Admin Hub", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, color = PivotNavy)) },
                actions = {
                    TextButton(onClick = onLogout) {
                        Icon(Icons.Default.Logout, contentDescription = null, tint = PivotNavy, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Logout", color = PivotNavy, fontWeight = FontWeight.SemiBold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                AdminTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        icon = { Icon(tab.icon, contentDescription = null, tint = if (selectedTab == tab) PivotNavy else Color.Gray) },
                        label = { Text(tab.label, color = if (selectedTab == tab) PivotNavy else Color.Gray, style = MaterialTheme.typography.labelSmall) },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = PivotLightBg2)
                    )
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize().background(Color.White)) {
            when (selectedTab) {
                AdminTab.KAVI_FEED -> AdminKaviOperationsView(
                    logs = kaviLogs,
                    runners = runnersList,
                    compRealtors = compRealtorsList,
                    onInviteRunner = { showInviteRunnerDialog = true },
                    onAddCompRealtor = { showAddCompRealtorDialog = true }
                )
                AdminTab.RUNNERS -> AdminRunnersManagementView(runners = runnersList, onInviteRunner = { showInviteRunnerDialog = true })
                AdminTab.REALTORS -> AdminCompRealtorsView(realtors = compRealtorsList, onAddRealtor = { showAddCompRealtorDialog = true })
            }
        }
    }

    if (showInviteRunnerDialog) {
        var rName by remember { mutableStateOf("") }
        var rEmail by remember { mutableStateOf("") }
        AlertDialog(
            containerColor = Color.White,
            titleContentColor = PivotNavy,
            textContentColor = PivotNavy,
            onDismissRequest = { showInviteRunnerDialog = false },
            title = { Text("Invite Free Photo Runner", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Creates a free invite-only Runner account with access exclusively to the Photo & Router app.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = rName, onValueChange = { rName = it }, label = { Text("Runner Full Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = rEmail, onValueChange = { rEmail = it }, label = { Text("Email Address") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (rName.isNotBlank() && rEmail.isNotBlank()) {
                            runnersList.add(Pair(rName, rEmail))
                            kaviLogs.add(0, KaviLogEntry("k_${System.currentTimeMillis() % 10000}", "Just now", "Runner Invite", "Kavi dispatched invite credentials to photo runner $rName ($rEmail)."))
                            showInviteRunnerDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PivotNavy)
                ) {
                    Text("Send Invite Link")
                }
            },
            dismissButton = {
                TextButton(onClick = { showInviteRunnerDialog = false }) { Text("Cancel", color = Color.Gray) }
            }
        )
    }

    if (showAddCompRealtorDialog) {
        var cName by remember { mutableStateOf("") }
        var cEmail by remember { mutableStateOf("") }
        AlertDialog(
            containerColor = Color.White,
            titleContentColor = PivotNavy,
            textContentColor = PivotNavy,
            onDismissRequest = { showAddCompRealtorDialog = false },
            title = { Text("Add Founder / Comp Realtor ($0/mo)", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Creates a free Founder / Comp ($0/mo) Realtor account with full access to PIVOT Pro features.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = cName, onValueChange = { cName = it }, label = { Text("Realtor Full Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = cEmail, onValueChange = { cEmail = it }, label = { Text("Email Address") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (cName.isNotBlank() && cEmail.isNotBlank()) {
                            compRealtorsList.add(Pair(cName, cEmail))
                            kaviLogs.add(0, KaviLogEntry("k_${System.currentTimeMillis() % 10000}", "Just now", "Comp Subscription", "Kavi provisioned Founder Comp ($0/mo) access for $cName ($cEmail)."))
                            showAddCompRealtorDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PivotNavy)
                ) {
                    Text("Provision Comp Account")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddCompRealtorDialog = false }) { Text("Cancel", color = Color.Gray) }
            }
        )
    }
}

enum class AdminTab(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    KAVI_FEED("Operations", Icons.Default.SmartToy),
    RUNNERS("Photo Runners", Icons.Default.DirectionsRun),
    REALTORS("Comp Realtors", Icons.Default.People)
}

@Composable
fun AdminKaviOperationsView(
    logs: List<KaviLogEntry>,
    runners: List<Pair<String, String>>,
    compRealtors: List<Pair<String, String>>,
    onInviteRunner: () -> Unit,
    onAddCompRealtor: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Kavi Status Header Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = PivotNavy),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Operations", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onInviteRunner,
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = PivotNavy),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("+ Invite Photo Runner", fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = onAddCompRealtor,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669), contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("+ Add Comp Realtor", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item {
            Text("Recent Activity", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = PivotNavy)
        }

        items(logs) { log ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(log.actionType, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PivotNavy)
                        Text(log.timestamp, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                    Text(log.description, style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                }
            }
        }
    }
}

@Composable
fun AdminRunnersManagementView(
    runners: List<Pair<String, String>>,
    onInviteRunner: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Invite-Only Photo Runners", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = PivotNavy)
                    Text("Runners have restricted access exclusively to the Photo & Router app.", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                }
                Button(onClick = onInviteRunner, colors = ButtonDefaults.buttonColors(containerColor = PivotNavy), shape = RoundedCornerShape(16.dp)) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Invite Runner")
                }
            }
        }

        items(runners) { (name, email) ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PivotNavy)
                    Text("Email: $email", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                    Surface(color = Color(0xFFD1FAE5), shape = RoundedCornerShape(6.dp)) {
                        Text("Active Runner", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color(0xFF065F46), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun AdminCompRealtorsView(
    realtors: List<Pair<String, String>>,
    onAddRealtor: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Founder / Comp Realtors ($0/mo)", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = PivotNavy)
                    Text("Manage comp realtor accounts and founder tier permissions.", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                }
                Button(onClick = onAddRealtor, colors = ButtonDefaults.buttonColors(containerColor = PivotNavy), shape = RoundedCornerShape(16.dp)) {
                    Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Comp Realtor")
                }
            }
        }

        items(realtors) { (name, email) ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PivotNavy)
                    Text("Email: $email", style = MaterialTheme.typography.bodySmall, color = Color.DarkGray)
                    Surface(color = Color(0xFFFEF3C7), shape = RoundedCornerShape(6.dp)) {
                        Text("Founder Comp Tier ($0/mo)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color(0xFF92400E), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
            }
        }
    }
}
