package com.example.ui.memory

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.CharacterMemoryItemEntity
import com.example.data.local.CharacterMemoryProfileEntity
import com.example.data.local.MemoryCategory
import com.example.data.local.MemoryScope
import com.example.data.preferences.DiamondEconomy
import com.example.ui.components.DiamondBalancePill
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CharacterMemoryScreen(
    viewModel: CharacterMemoryViewModel,
    onNavigateBack: () -> Unit,
    onOpenDiamondShop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedMainTab by remember { mutableIntStateOf(0) } // 0 = Profile, 1 = Archive
    var selectedProfileScope by remember { mutableStateOf(MemoryScope.CHARACTER) }
    var selectedCategoryFilter by remember { mutableStateOf<MemoryCategory?>(null) }
    var showAddItemDialog by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Memori ${uiState.character?.name ?: "Karakter"}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (uiState.isOwnerAccount) {
                                "Owner VIP • Ingatan Inti Gratis Tanpa Batas"
                            } else {
                                "Ingatan Inti: ${DiamondEconomy.COST_CORE_MEMORY} 💎 / pin"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (uiState.isOwnerAccount) Color(0xFFFDE68A) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("memory_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Kembali"
                        )
                    }
                },
                actions = {
                    DiamondBalancePill(
                        balance = uiState.diamondBalance,
                        claimableCount = 0,
                        onClick = onOpenDiamondShop,
                        testTagName = "memory_diamond_pill"
                    )
                    IconButton(
                        onClick = viewModel::syncFromChat,
                        enabled = !uiState.isSyncing,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("memory_sync_chat_button")
                    ) {
                        if (uiState.isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = "Sinkronkan memori dari riwayat chat"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            if (selectedMainTab == 1) {
                FloatingActionButton(
                    onClick = { showAddItemDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .testTag("memory_add_archive_fab")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Tambah catatan memori"
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
            ) {
                SecondaryTabRow(
                    selectedTabIndex = selectedMainTab,
                    containerColor = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    Tab(
                        selected = selectedMainTab == 0,
                        onClick = { selectedMainTab = 0 },
                        text = { Text("Profile") },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("memory_tab_profile")
                    )
                    Tab(
                        selected = selectedMainTab == 1,
                        onClick = { selectedMainTab = 1 },
                        text = { Text("Archive (${uiState.memoryItems.size})") },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Psychology,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("memory_tab_archive")
                    )
                }

                if (selectedMainTab == 0) {
                    val activeProfile = if (selectedProfileScope == MemoryScope.CHARACTER) {
                        uiState.characterProfile
                    } else {
                        uiState.meProfile
                    }
                    MemoryProfileTabContent(
                        selectedScope = selectedProfileScope,
                        onSelectScope = { selectedProfileScope = it },
                        profile = activeProfile,
                        characterName = uiState.character?.name ?: "Karakter",
                        onSaveProfile = viewModel::saveProfile
                    )
                } else {
                    MemoryArchiveTabContent(
                        items = uiState.memoryItems,
                        selectedFilter = selectedCategoryFilter,
                        onSelectFilter = { selectedCategoryFilter = it },
                        isOwnerAccount = uiState.isOwnerAccount,
                        onToggleCorePin = viewModel::toggleCorePin,
                        onDeleteItem = viewModel::deleteItem,
                        onAddClick = { showAddItemDialog = true }
                    )
                }
            }
        }
    }

    if (showAddItemDialog) {
        AddMemoryArchiveDialog(
            isOwnerAccount = uiState.isOwnerAccount,
            onConfirm = { category, content, pinAsCore ->
                showAddItemDialog = false
                viewModel.addArchiveItem(category, content, pinAsCore)
            },
            onDismiss = { showAddItemDialog = false }
        )
    }

    if (uiState.showInsufficientDiamondDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissInsufficientDiamondDialog,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Diamond,
                    contentDescription = null,
                    tint = Color(0xFF38BDF8),
                    modifier = Modifier.size(30.dp)
                )
            },
            title = { Text("Diamond Tidak Cukup") },
            text = {
                Text(
                    text = "Menyematkan catatan menjadi Ingatan Inti membutuhkan ${DiamondEconomy.COST_CORE_MEMORY} Diamond agar selalu diprioritaskan di setiap respons karakter. Saldo kamu saat ini ${DiamondEconomy.formatDiamonds(uiState.diamondBalance)} Diamond.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.dismissInsufficientDiamondDialog()
                        onOpenDiamondShop()
                    },
                    modifier = Modifier.testTag("memory_go_diamond_shop_button")
                ) {
                    Text("Isi Diamond / Misi")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissInsufficientDiamondDialog) {
                    Text("Tutup")
                }
            }
        )
    }
}

@Composable
private fun MemoryProfileTabContent(
    selectedScope: MemoryScope,
    onSelectScope: (MemoryScope) -> Unit,
    profile: CharacterMemoryProfileEntity?,
    characterName: String,
    onSaveProfile: (CharacterMemoryProfileEntity) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MemoryScope.entries.forEach { scope ->
                val selected = selectedScope == scope
                val label = if (scope == MemoryScope.CHARACTER) "Karakter ($characterName)" else "Me (Dirimu)"
                FilterChip(
                    selected = selected,
                    onClick = { onSelectScope(scope) },
                    label = {
                        Text(
                            text = label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = if (selected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else null,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("memory_scope_${scope.name.lowercase()}")
                )
            }
        }

        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = if (selectedScope == MemoryScope.CHARACTER) {
                    "Data identitas dan kebiasaan $characterName akan diingat terus selama obrolan dan otomatis diperbarui dari percakapan."
                } else {
                    "Data tentang dirimu (Me) membantu $characterName mengenali panggilan, hobi, tujuan, dan kondisimu secara konsisten."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp)
            )
        }

        if (profile != null) {
            var nickname by remember(profile.id, profile.updatedAt) { mutableStateOf(profile.nickname) }
            var age by remember(profile.id, profile.updatedAt) { mutableStateOf(profile.age) }
            var gender by remember(profile.id, profile.updatedAt) { mutableStateOf(profile.gender) }
            var corePersonality by remember(profile.id, profile.updatedAt) { mutableStateOf(profile.corePersonality) }
            var likes by remember(profile.id, profile.updatedAt) { mutableStateOf(profile.likes) }
            var dislikes by remember(profile.id, profile.updatedAt) { mutableStateOf(profile.dislikes) }
            var identity by remember(profile.id, profile.updatedAt) { mutableStateOf(profile.identity) }
            var origin by remember(profile.id, profile.updatedAt) { mutableStateOf(profile.origin) }
            var currentLocation by remember(profile.id, profile.updatedAt) { mutableStateOf(profile.currentLocation) }
            var communicationStyle by remember(profile.id, profile.updatedAt) { mutableStateOf(profile.communicationStyle) }
            var longTermGoals by remember(profile.id, profile.updatedAt) { mutableStateOf(profile.longTermGoals) }
            var currentConcerns by remember(profile.id, profile.updatedAt) { mutableStateOf(profile.currentConcerns) }

            MemoryProfileField("Nama Panggilan", nickname, { nickname = it }, "memory_field_nickname")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    MemoryProfileField("Usia", age, { age = it }, "memory_field_age")
                }
                Box(modifier = Modifier.weight(1f)) {
                    MemoryProfileField("Jenis Kelamin", gender, { gender = it }, "memory_field_gender")
                }
            }
            MemoryProfileField("Kepribadian Inti", corePersonality, { corePersonality = it }, "memory_field_personality", minLines = 2)
            MemoryProfileField("Kesukaan", likes, { likes = it }, "memory_field_likes")
            MemoryProfileField("Ketidaksukaan", dislikes, { dislikes = it }, "memory_field_dislikes")
            MemoryProfileField("Identitas", identity, { identity = it }, "memory_field_identity")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    MemoryProfileField("Asal", origin, { origin = it }, "memory_field_origin")
                }
                Box(modifier = Modifier.weight(1f)) {
                    MemoryProfileField("Lokasi Saat Ini", currentLocation, { currentLocation = it }, "memory_field_location")
                }
            }
            MemoryProfileField("Gaya Komunikasi", communicationStyle, { communicationStyle = it }, "memory_field_comm_style")
            MemoryProfileField("Tujuan Jangka Panjang", longTermGoals, { longTermGoals = it }, "memory_field_goals", minLines = 2)
            MemoryProfileField("Kekhawatiran Saat Ini", currentConcerns, { currentConcerns = it }, "memory_field_concerns", minLines = 2)

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    onSaveProfile(
                        profile.copy(
                            nickname = nickname.trim(),
                            age = age.trim(),
                            gender = gender.trim(),
                            corePersonality = corePersonality.trim(),
                            likes = likes.trim(),
                            dislikes = dislikes.trim(),
                            identity = identity.trim(),
                            origin = origin.trim(),
                            currentLocation = currentLocation.trim(),
                            communicationStyle = communicationStyle.trim(),
                            longTermGoals = longTermGoals.trim(),
                            currentConcerns = currentConcerns.trim()
                        )
                    )
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("memory_save_profile_button")
            ) {
                Text("Simpan Profil Memori")
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun MemoryProfileField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    tag: String,
    minLines: Int = 1
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        minLines = minLines,
        maxLines = if (minLines > 1) 4 else 2,
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
    )
}

@Composable
private fun MemoryArchiveTabContent(
    items: List<CharacterMemoryItemEntity>,
    selectedFilter: MemoryCategory?,
    onSelectFilter: (MemoryCategory?) -> Unit,
    isOwnerAccount: Boolean,
    onToggleCorePin: (CharacterMemoryItemEntity) -> Unit,
    onDeleteItem: (String) -> Unit,
    onAddClick: () -> Unit
) {
    val filteredItems = remember(items, selectedFilter) {
        if (selectedFilter == null) items else items.filter { it.category == selectedFilter.name }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedFilter == null,
                onClick = { onSelectFilter(null) },
                label = { Text("All (${items.size})") },
                modifier = Modifier.testTag("memory_filter_all")
            )
            MemoryCategory.entries.forEach { cat ->
                val count = items.count { it.category == cat.name }
                FilterChip(
                    selected = selectedFilter == cat,
                    onClick = { onSelectFilter(cat) },
                    label = { Text("${cat.label} ($count)") },
                    modifier = Modifier.testTag("memory_filter_${cat.name.lowercase()}")
                )
            }
        }

        if (filteredItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "Belum Ada Catatan Arsip",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Fakta penting, janji, dan kondisi dari obrolan akan tersimpan otomatis di sini. Kamu juga bisa menambahkan catatan manual.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FilledTonalButton(onClick = onAddClick) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tambah Catatan")
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = 88.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            ) {
                items(items = filteredItems, key = { it.id }) { item ->
                    MemoryArchiveCard(
                        item = item,
                        isOwnerAccount = isOwnerAccount,
                        onToggleCorePin = { onToggleCorePin(item) },
                        onDelete = { onDeleteItem(item.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MemoryArchiveCard(
    item: CharacterMemoryItemEntity,
    isOwnerAccount: Boolean,
    onToggleCorePin: () -> Unit,
    onDelete: () -> Unit
) {
    val category = MemoryCategory.fromStored(item.category)
    val categoryColor = when (category) {
        MemoryCategory.PERISTIWA_PENTING -> Color(0xFF38BDF8)
        MemoryCategory.KESEPAKATAN_JANJI -> Color(0xFFF472B6)
        MemoryCategory.SEDANG_APA -> Color(0xFF34D399)
    }
    val dateLabel = remember(item.updatedAt) {
        SimpleDateFormat("dd MMM • HH:mm", Locale("id", "ID")).format(Date(item.updatedAt))
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (item.isCore) Color(0xFF171C33) else MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (item.isCore) 1.5.dp else 1.dp,
            color = if (item.isCore) Color(0xFFFBBF24) else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("memory_archive_card_${item.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = categoryColor.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = category.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = categoryColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (item.isCore) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0x33FBBF24)
                        ) {
                            Text(
                                text = "INGATAN INTI",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFFFDE68A),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("memory_delete_item_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Hapus catatan memori",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Text(
                text = item.content,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (item.isCore) {
                    OutlinedButton(
                        onClick = onToggleCorePin,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("memory_core_toggle_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bookmark,
                            contentDescription = null,
                            tint = Color(0xFFFBBF24),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Lepas Ingatan Inti", style = MaterialTheme.typography.labelMedium)
                    }
                } else {
                    FilledTonalButton(
                        onClick = onToggleCorePin,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = Color(0x33FBBF24),
                            contentColor = Color(0xFFFDE68A)
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("memory_core_toggle_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkBorder,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        val label = if (isOwnerAccount) {
                            "Jadikan Ingatan Inti (Gratis)"
                        } else {
                            "Jadikan Ingatan Inti (${DiamondEconomy.COST_CORE_MEMORY} 💎)"
                        }
                        Text(label, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun AddMemoryArchiveDialog(
    isOwnerAccount: Boolean,
    onConfirm: (MemoryCategory, String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf(MemoryCategory.PERISTIWA_PENTING) }
    var content by remember { mutableStateOf("") }
    var pinAsCore by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("Tambah Catatan Memori") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Pilih kategori catatan untuk arsip memori karakter:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MemoryCategory.entries.forEach { cat ->
                        val selected = selectedCategory == cat
                        Surface(
                            onClick = { selectedCategory = cat },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = cat.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Isi Catatan") },
                    placeholder = { Text("Misal: Besok janji makan malam jam 7 di kafe.") },
                    minLines = 2,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("memory_add_content_input")
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Checkbox(
                        checked = pinAsCore,
                        onCheckedChange = { pinAsCore = it },
                        modifier = Modifier.testTag("memory_add_core_checkbox")
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isOwnerAccount) {
                            "Langsung jadikan Ingatan Inti (Gratis • Owner)"
                        } else {
                            "Langsung jadikan Ingatan Inti (${DiamondEconomy.COST_CORE_MEMORY} 💎)"
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedCategory, content.trim(), pinAsCore) },
                enabled = content.trim().isNotEmpty(),
                modifier = Modifier.testTag("memory_add_confirm_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
