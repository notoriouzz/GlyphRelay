package com.tartaruzz.glyphrelay.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tartaruzz.glyphrelay.R
import com.tartaruzz.glyphrelay.data.LibraryStore
import com.tartaruzz.glyphrelay.data.Settings
import com.tartaruzz.glyphrelay.domain.Group
import com.tartaruzz.glyphrelay.domain.Library
import com.tartaruzz.glyphrelay.domain.Rule
import com.tartaruzz.glyphrelay.domain.SortOrder
import com.tartaruzz.glyphrelay.domain.delete
import com.tartaruzz.glyphrelay.domain.deleteGroup
import com.tartaruzz.glyphrelay.domain.moveToGroup
import com.tartaruzz.glyphrelay.domain.reorder
import com.tartaruzz.glyphrelay.domain.restore
import com.tartaruzz.glyphrelay.domain.saveGroup
import com.tartaruzz.glyphrelay.domain.setEnabled
import com.tartaruzz.glyphrelay.domain.shiftGroup
import com.tartaruzz.glyphrelay.domain.testable
import com.tartaruzz.glyphrelay.domain.visibleRules
import com.tartaruzz.glyphrelay.domain.worked
import com.tartaruzz.glyphrelay.service.ExpansionService
import java.util.UUID
import kotlinx.coroutines.launch

/** What Android and the user have actually switched on. Active is only shown when all of it is true. */
internal enum class ServiceStatus(val label: Int) {
    PERMISSION(R.string.state_permission),
    WAITING(R.string.state_waiting),
    OFF(R.string.expansion_state_off),
    NO_RULES(R.string.state_no_rule),
    ON(R.string.active),
}

@Composable
internal fun HomeScreen(
    store: LibraryStore,
    library: Library,
    settings: Settings,
    status: ServiceStatus,
    onSettings: ((Settings) -> Settings) -> Unit,
    onOpenPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onExport: (Set<String>) -> Unit,
    created: String?,
    onCreatedShown: () -> Unit,
    onEdit: (ruleId: String?, duplicate: Boolean) -> Unit,
    onStarter: (Starter) -> Unit,
    onTest: (ruleId: String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val resources = LocalResources.current
    val snackbar = remember { SnackbarHostState() }
    var groupId by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var selection by remember { mutableStateOf(emptySet<String>()) }
    var moving by remember { mutableStateOf<Set<String>?>(null) }
    var naming by remember { mutableStateOf<Group?>(null) }
    var deletingGroup by remember { mutableStateOf<Group?>(null) }

    val group = groupId?.takeIf { id -> library.groups.any { it.id == id } }
    val rules = remember(library, group, query, settings.sort) { library.visibleRules(group, query, settings.sort) }
    val selected = selection.intersect(library.rules.mapTo(HashSet(), Rule::id))
    val undo = stringResource(R.string.undo)
    val deleted by store.deleted.collectAsState()

    fun delete(ids: Set<String>) {
        selection = emptySet()
        scope.launch {
            val rules = library.rules.filter { it.id in ids }
            if (store.tryUpdate { it.delete(ids) } != null) store.deleted.value = rules
        }
    }

    // A newer deletion takes the place of the message, and the message returns after a rotation or another screen.
    LaunchedEffect(deleted) {
        if (deleted.isEmpty()) return@LaunchedEffect
        val result = snackbar.showSnackbar(
            resources.getQuantityString(R.plurals.rules_deleted, deleted.size, deleted.size),
            undo, duration = SnackbarDuration.Long,
        )
        if (result != SnackbarResult.ActionPerformed || store.tryUpdate { it.restore(deleted) } != null) {
            store.deleted.compareAndSet(deleted, emptyList())
        }
    }

    val test = stringResource(R.string.test)
    val fresh = created?.let { id -> library.rules.firstOrNull { it.id == id } }
    LaunchedEffect(fresh?.id) {
        if (fresh == null) return@LaunchedEffect
        try {
            val result = snackbar.showSnackbar(
                resources.getString(R.string.rule_saved),
                test.takeIf { status == ServiceStatus.ON && fresh.enabled }, duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) onTest(fresh.id)
        } finally {
            onCreatedShown()
        }
    }

    fun setEnabled(ids: Set<String>, enabled: Boolean) {
        selection = emptySet()
        scope.launch {
            val changed = store.tryUpdate { it.setEnabled(ids, enabled) } ?: return@launch
            val skipped = changed.rules.count { it.id in ids && it.enabled != enabled }
            if (skipped > 0) {
                snackbar.showSnackbar(resources.getQuantityString(R.plurals.rules_conflict, skipped, skipped))
            }
        }
    }

    fun search(on: Boolean) {
        searching = on
        if (!on) query = ""
    }

    BackHandler(searching) { search(false) }
    BackHandler(selected.isNotEmpty()) { selection = emptySet() }

    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.safeDrawingPadding().imePadding()) {
            Column(Modifier.fillMaxSize()) {
                val top: @Composable (Modifier) -> Unit = { modifier ->
                    if (selected.isEmpty()) TitleBar(modifier, searching, ::search, onOpenSettings) else SelectionBar(
                        modifier,
                        count = selected.size,
                        onClose = { selection = emptySet() },
                        onEnable = { setEnabled(selected, true) },
                        onDisable = { setEnabled(selected, false) },
                        onMove = { moving = selected },
                        onExport = { onExport(selected); selection = emptySet() },
                        onDelete = { delete(selected) },
                    )
                }
                val state: @Composable (Modifier) -> Unit = { modifier ->
                    StatusBar(modifier, status, settings.enabled, onOpenPermission) { on ->
                        onSettings { it.copy(enabled = on) }
                    }
                }
                val search: @Composable (Modifier) -> Unit = { modifier ->
                    SearchBar(modifier, query, { query = it }, settings.sort) { sort -> onSettings { it.copy(sort = sort) } }
                }
                val tabs: @Composable (Modifier) -> Unit = { modifier ->
                    GroupTabs(
                        modifier,
                        groups = library.groups.sortedBy(Group::position),
                        selected = group,
                        onSelect = { groupId = it },
                        onAdd = { naming = Group("", "") },
                        onRename = { naming = it },
                        onShift = { id, by -> scope.launch { store.tryUpdate { it.shiftGroup(id, by) } } },
                        onDelete = { deletingGroup = it },
                    )
                }
                // Without the service nothing would happen in the field, and the status bar says what is needed.
                val tryIt: @Composable (Modifier) -> Unit = { modifier ->
                    if (status == ServiceStatus.ON || status == ServiceStatus.NO_RULES) {
                        TryBar(modifier, library, settings) { onTest("") }
                    }
                }
                // A phone on its side has little height, so the bars share two rows there.
                if (LocalConfiguration.current.screenHeightDp < 480) {
                    for ((left, right) in listOf(top to state, (if (searching) search else tryIt) to tabs)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            left(Modifier.weight(1f))
                            right(Modifier.weight(1f))
                        }
                    }
                } else {
                    for (bar in listOf(top, state, if (searching) search else tryIt, tabs)) bar(Modifier.fillMaxWidth())
                }
                RuleTable(
                    rules = rules,
                    selected = selected,
                    reorderable = settings.sort == SortOrder.MANUAL && query.isBlank() && selected.isEmpty(),
                    modifier = Modifier.weight(1f),
                    empty = {
                        if (library.rules.isEmpty() && query.isBlank()) Starters(onStarter)
                        else Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(
                                stringResource(if (query.isBlank()) R.string.empty_list else R.string.no_results),
                                color = LocalTokens.current.secondary,
                            )
                        }
                    },
                    onOpen = { onEdit(it.id, false) },
                    onToggleSelect = { selection = if (it.id in selected) selected - it.id else selected + it.id },
                    onReorder = { ids -> scope.launch { store.tryUpdate { it.reorder(ids) } } },
                ) { rule, close ->
                    MenuItem(R.string.edit, close) { onEdit(rule.id, false) }
                    if (rule.enabled) MenuItem(R.string.test, close) { onTest(rule.id) }
                    MenuItem(R.string.duplicate, close) { onEdit(rule.id, true) }
                    MenuItem(R.string.copy_replacement, close) {
                        context.getSystemService(ClipboardManager::class.java)
                            .setPrimaryClip(ClipData.newPlainText(null, rule.replacement))
                    }
                    MenuItem(R.string.move, close) { moving = setOf(rule.id) }
                    MenuItem(if (rule.enabled) R.string.disable else R.string.enable, close) {
                        setEnabled(setOf(rule.id), !rule.enabled)
                    }
                    MenuItem(R.string.delete, close) { delete(setOf(rule.id)) }
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        pluralStringResource(R.plurals.rule_count, rules.size, rules.size),
                        Modifier.weight(1f), color = LocalTokens.current.secondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Button({ onEdit(null, false) }, Modifier.heightIn(min = 48.dp), shape = MaterialTheme.shapes.small) {
                        Icon(painterResource(R.drawable.ic_add), null, Modifier.size(18.dp))
                        Text(stringResource(R.string.new_rule), Modifier.padding(start = 8.dp))
                    }
                }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 56.dp))
        }
    }

    moving?.let { ids ->
        GroupChoiceDialog(
            stringResource(R.string.move_to_group), library,
            selected = library.rules.filter { it.id in ids }.map(Rule::groupId).distinct().singleOrNull(),
            onDismiss = { moving = null },
        ) { target ->
            selection = emptySet()
            scope.launch { store.tryUpdate { it.moveToGroup(ids, target) } }
        }
    }
    naming?.let { target ->
        GroupNameDialog(library, target, onDismiss = { naming = null }) { name ->
            val id = target.id.ifEmpty { UUID.randomUUID().toString() }
            scope.launch {
                if (store.tryUpdate { it.saveGroup(id, name) } != null) groupId = id
            }
        }
    }
    deletingGroup?.let { target ->
        ConfirmDialog(
            stringResource(R.string.delete_group_title, target.name), stringResource(R.string.delete_group_text),
            stringResource(R.string.delete), onDismiss = { deletingGroup = null },
        ) { scope.launch { store.tryUpdate { it.deleteGroup(target.id) } } }
    }
}

@Composable
private fun TitleBar(modifier: Modifier, searching: Boolean, onSearch: (Boolean) -> Unit, onOpenSettings: () -> Unit) {
    Row(
        modifier.heightIn(min = 56.dp).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Logo(Modifier.size(32.dp))
        Text(
            stringResource(R.string.app_name), Modifier.weight(1f).padding(start = 12.dp).semantics { heading() },
            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium,
        )
        if (searching) IconAction(R.drawable.ic_close, stringResource(R.string.close_search)) { onSearch(false) }
        else IconAction(R.drawable.ic_search, stringResource(R.string.search_sort)) { onSearch(true) }
        IconAction(R.drawable.ic_settings, stringResource(R.string.settings), onClick = onOpenSettings)
    }
}

@Composable
private fun SelectionBar(
    modifier: Modifier,
    count: Int,
    onClose: () -> Unit,
    onEnable: () -> Unit,
    onDisable: () -> Unit,
    onMove: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Row(
        modifier.heightIn(min = 56.dp).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconAction(R.drawable.ic_close, stringResource(R.string.cancel_selection), onClick = onClose)
        Text(
            pluralStringResource(R.plurals.selected_count, count, count), Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
        )
        IconAction(R.drawable.ic_folder, stringResource(R.string.move), onClick = onMove)
        IconAction(R.drawable.ic_delete, stringResource(R.string.delete), onClick = onDelete)
        Box {
            IconAction(R.drawable.ic_more, stringResource(R.string.more_actions)) { open = true }
            DropdownMenu(open, { open = false }) {
                MenuItem(R.string.enable, { open = false }, onEnable)
                MenuItem(R.string.disable, { open = false }, onDisable)
                MenuItem(R.string.export, { open = false }, onExport)
            }
        }
    }
}

@Composable
internal fun StatusBar(
    modifier: Modifier,
    status: ServiceStatus,
    enabled: Boolean,
    onOpenPermission: () -> Unit,
    onChange: (Boolean) -> Unit,
) {
    Column(modifier.padding(horizontal = 16.dp)) {
        // The switch only shows when it decides something. Next to "permission required" it would say the opposite.
        if (status == ServiceStatus.ON || status == ServiceStatus.OFF) {
            ToggleRow(stringResource(status.label), enabled, onChange = onChange)
        } else {
            Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) { Text(stringResource(status.label)) }
        }
        if (status == ServiceStatus.PERMISSION) {
            Button(
                onOpenPermission, Modifier.padding(bottom = 8.dp).heightIn(min = 48.dp),
                shape = MaterialTheme.shapes.small,
            ) { Text(stringResource(R.string.open_settings)) }
        }
    }
}

/** A place to type a shortcut without leaving the list. The arrow opens the test screen with every shortcut. */
@Composable
private fun TryBar(modifier: Modifier, library: Library, settings: Settings, onMore: () -> Unit) {
    val tokens = LocalTokens.current
    val rules = remember(library) { library.rules.testable().ifEmpty { listOf(ExpansionService.DEMO_RULE) } }
    var text by rememberSaveable { mutableStateOf("") }
    var worked by rememberSaveable { mutableStateOf<String?>(null) }
    TextField(
        value = text,
        onValueChange = { new ->
            val done = rules.firstOrNull { it.worked(text, new) { it.result(settings) } }
            if (done != null) worked = done.trigger else if (new.isEmpty()) worked = null
            text = new
        },
        modifier = modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            .semantics { testTagsAsResourceId = true }.testTag(ExpansionService.TEST_FIELD),
        placeholder = { Text(stringResource(R.string.try_hint, rules.example().trigger), maxLines = 2, overflow = TextOverflow.Ellipsis) },
        trailingIcon = { IconAction(R.drawable.ic_forward, stringResource(R.string.test_title), onClick = onMore) },
        supportingText = worked?.let { trigger ->
            {
                Text(
                    stringResource(R.string.try_works, trigger),
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite }, tokens.accentText,
                )
            }
        },
        singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        shape = MaterialTheme.shapes.large,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = tokens.header, unfocusedContainerColor = tokens.header,
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
        ),
    )
}

/** Examples for an empty list. A tap opens the editor with the shortcut filled in. */
internal enum class Starter(val trigger: Int, val label: Int, val replacement: String = "") {
    MAIL(R.string.start_mail, R.string.start_mail_text),
    ADDRESS(R.string.start_address, R.string.start_address_text),
    DATE(R.string.start_date, R.string.start_date_text, "{date}"),
}

@Composable
private fun Starters(onStarter: (Starter) -> Unit) {
    val tokens = LocalTokens.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text(stringResource(R.string.start_title), Modifier.padding(16.dp), color = tokens.secondary)
        for (starter in Starter.entries) {
            Relay(
                stringResource(starter.trigger), stringResource(starter.label),
                Modifier.fillMaxWidth().clickable(role = Role.Button) { onStarter(starter) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun SearchBar(
    modifier: Modifier,
    query: String,
    onQuery: (String) -> Unit,
    sort: SortOrder,
    onSort: (SortOrder) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (query.isEmpty()) focus.requestFocus() }
    Row(
        modifier.padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = query, onValueChange = onQuery, modifier = Modifier.weight(1f).focusRequester(focus), singleLine = true,
            placeholder = { Text(stringResource(R.string.search)) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) },
            trailingIcon = if (query.isEmpty()) null else {
                { IconAction(R.drawable.ic_close, stringResource(R.string.clear_search)) { onQuery("") } }
            },
            shape = MaterialTheme.shapes.small,
        )
        Box {
            IconAction(R.drawable.ic_sort, stringResource(R.string.sort)) { open = true }
            DropdownMenu(open, { open = false }) {
                for (option in SortOrder.entries) {
                    DropdownMenuItem(
                        text = { Text(stringResource(option.label)) },
                        trailingIcon = if (option != sort) null else {
                            { Icon(painterResource(R.drawable.ic_check), null) }
                        },
                        onClick = { open = false; onSort(option) },
                        modifier = Modifier.semantics { selected = option == sort },
                    )
                }
            }
        }
    }
}

private val SortOrder.label: Int
    get() = when (this) {
        SortOrder.ALPHABETICAL -> R.string.sort_alphabetical
        SortOrder.MODIFIED -> R.string.sort_modified
        SortOrder.MANUAL -> R.string.sort_manual
    }

@Composable
private fun GroupTabs(
    modifier: Modifier,
    groups: List<Group>,
    selected: String?,
    onSelect: (String?) -> Unit,
    onAdd: () -> Unit,
    onRename: (Group) -> Unit,
    onShift: (String, Int) -> Unit,
    onDelete: (Group) -> Unit,
) {
    Row(
        modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Tab(stringResource(R.string.all), selected == null) { onSelect(null) }
        for ((index, group) in groups.withIndex()) {
            var open by remember(group.id) { mutableStateOf(false) }
            Box {
                Tab(group.name, selected == group.id, menu = true) {
                    if (selected == group.id) open = true else onSelect(group.id)
                }
                DropdownMenu(open, { open = false }) {
                    MenuItem(R.string.rename, { open = false }) { onRename(group) }
                    if (index > 0) MenuItem(R.string.move_left, { open = false }) { onShift(group.id, -1) }
                    if (index < groups.lastIndex) {
                        MenuItem(R.string.move_right, { open = false }) { onShift(group.id, 1) }
                    }
                    MenuItem(R.string.delete, { open = false }) { onDelete(group) }
                }
            }
        }
        IconAction(R.drawable.ic_add, stringResource(R.string.add_group), onClick = onAdd)
    }
}

/** The colored label is compact, but the whole 48 dp row reacts to touch. */
@Composable
private fun Tab(label: String, selected: Boolean, menu: Boolean = false, onClick: () -> Unit) {
    val tokens = LocalTokens.current
    Box(
        Modifier.heightIn(min = 48.dp).selectable(selected, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.background(if (selected) tokens.selectedTab else Color.Transparent, MaterialTheme.shapes.small)
                .padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, color = if (selected) tokens.accentText else tokens.secondary, fontWeight = FontWeight.Medium)
            if (menu && selected) {
                Icon(
                    painterResource(R.drawable.ic_expand), stringResource(R.string.group_options),
                    Modifier.padding(start = 4.dp).size(16.dp), tint = tokens.accentText,
                )
            }
        }
    }
}
