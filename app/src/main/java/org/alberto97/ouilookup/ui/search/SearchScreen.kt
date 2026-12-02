package org.alberto97.ouilookup.ui.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import org.alberto97.ouilookup.R
import org.alberto97.ouilookup.db.Oui
import org.alberto97.ouilookup.ui.Destinations
import org.alberto97.ouilookup.ui.theme.OUILookupTheme
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    navController: NavController,
    lifecycleOwner: LifecycleOwner = LocalLifecycleOwner.current
) {
    val text: String by viewModel.text.collectAsState("")
    val list: List<Oui> by viewModel.list.collectAsState(listOf())
    val lookupList: List<String> by viewModel.bulkLookupList.collectAsState(listOf())
    val placeholder by viewModel.placeholder.collectAsState(UiSearchPlaceholder.Instructions)
    val selectedOui by viewModel.selectedOui.collectAsState()

    val tfState = rememberTextFieldState()
    LaunchedEffect(tfState) {
        snapshotFlow { tfState.text.toString() }.collectLatest {
            viewModel.onTextChange(it)
        }
    }

    SideEffect(text) {
        if (text != tfState.text.toString()) {
            tfState.setTextAndPlaceCursorAtEnd(text)
        }
    }


    val clipboardPasteScope = rememberCoroutineScope()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME, lifecycleOwner) {
        clipboardPasteScope.launch {
            // Wait for the app to get focus
            delay(500.milliseconds)
            viewModel.checkClipboard()
        }
    }

    SearchScreen(
        onInfoClick = { navController.navigate(Destinations.ABOUT_ROUTE) },
        textFieldState = tfState,
        list = list,
        lookupList = lookupList,
        placeholder = placeholder,
        selectedOui = selectedOui,
        onOuiSelected = { oui -> viewModel.onOuiSelected(oui) }
    )
}

@Composable
fun SearchScreen(
    onInfoClick: () -> Unit,
    textFieldState: TextFieldState,
    list: List<Oui>,
    lookupList: List<String>,
    placeholder: UiSearchPlaceholder?,
    selectedOui: Oui?,
    onOuiSelected: (Oui?) -> Unit
) {
    val scrollState = rememberLazyListState()
    val bottomBarVisible by remember { derivedStateOf { scrollState.firstVisibleItemIndex == 0 } }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    Scaffold(
        bottomBar = {
            NavigationBar(
                visible = bottomBarVisible,
                onSettingsClick = onInfoClick,
                onSearchClick = {
                    focusRequester.requestFocus()
                    keyboardController?.show()
                },
            )
        }
    ) { contentPadding ->
        CompositionLocalProvider(
            // Disable overscroll effect
            LocalOverscrollFactory provides null
        ) {
            LazyColumn(
                Modifier
                    .padding(contentPadding)
                    .fillMaxWidth(),
            state = scrollState,
            ) {
                item {
                    Row(Modifier.padding(top = 26.dp)) {
                        Title()
                    }
                }
                stickyHeader {
                    Surface {
                        SearchBar(
                            modifier = Modifier.focusRequester(focusRequester),
                            state = textFieldState,
                            onClear = { textFieldState.clearText() }
                        )
                    }
                }
                item {
                    Box(Modifier.padding(horizontal = 14.dp)) {
                        ChipGroup(list = lookupList)
                    }
                }
                if (placeholder != null)
                    item {
                        Column(modifier = Modifier.fillParentMaxHeight(0.8f)) {
                            SearchPlaceholder(placeholder = placeholder)
                        }
                    }
                else
                    items(list) { oui ->
                        ListItem(
                            content = { Text(oui.orgName) },
                            supportingContent = { Text(oui.oui) },
                            modifier = Modifier.clickable { onOuiSelected(oui) }
                        )
                    }
            }
        }
    }

    selectedOui?.let { oui ->
        AlertDialog(
            onDismissRequest = { onOuiSelected(null) },
            title = { Text(oui.orgName) },
            text = { Text(oui.orgAddress) },
            confirmButton = {
                TextButton(onClick = { onOuiSelected(null) }) {
                    Text(stringResource(android.R.string.ok))
                }
            }
        )
    }
}

@Composable
private fun SearchBar(
    modifier: Modifier = Modifier,
    state: TextFieldState,
    onClear: () -> Unit
) {

    SearchBar(
        inputField = {
            SearchBarDefaults.InputField(
                textFieldState = state,
                searchBarState = rememberSearchBarState(),
                onSearch = {},
                placeholder = { Text(stringResource(R.string.search_text_field_placeholder)) },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                trailingIcon = { if (state.text.isNotEmpty()) ClearIcon(onClear) },
            )
        },
        modifier = modifier
            .fillMaxWidth()
            .padding(14.dp),
    )
}

@Composable
fun SearchBar(
    inputField: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = SearchBarDefaults.inputFieldShape,
    colors: SearchBarColors = SearchBarDefaults.colors(),
    tonalElevation: Dp = SearchBarDefaults.TonalElevation,
    shadowElevation: Dp = SearchBarDefaults.ShadowElevation,
) {
    SearchBarImpl(
        inputField = inputField,
        modifier = modifier,
        shape = shape,
        containerColor = colors.containerColor,
        contentColor = contentColorFor(colors.containerColor),
        tonalElevation = tonalElevation,
        shadowElevation = shadowElevation,
    )
}

@Composable
private fun SearchBarImpl(
    inputField: @Composable () -> Unit,
    modifier: Modifier,
    shape: Shape,
    containerColor: Color,
    contentColor: Color,
    tonalElevation: Dp,
    shadowElevation: Dp,
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = containerColor,
        contentColor = contentColor,
        tonalElevation = tonalElevation,
        shadowElevation = shadowElevation,
        content = inputField,
    )
}

@Composable
private fun ClearIcon(onClick: () -> Unit) {
    IconButton(onClick) {
        Icon(Icons.Rounded.Clear, contentDescription = "Clear")
    }
}

@Composable
private fun ChipGroup(list: List<String>) {
    LazyRow {
        items(list) { item ->
            ElevatedSuggestionChip(
                onClick = {},
                modifier = Modifier.padding(horizontal = 4.dp),
                label = { Text(item) }
            )
        }
    }
}

@Composable
private fun NavigationBar(
    @Suppress("UNUSED_PARAMETER")
    visible: Boolean,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
) {
    val density = LocalDensity.current
    AnimatedVisibility(
        visible = true,
        enter = slideInVertically {
            with(density) { 80.dp.roundToPx() }
        },
        exit = slideOutVertically {
            with(density) { 80.dp.roundToPx() }
        }
    ) {
        NavigationBar {
            NavigationBarItem(
                onClick = onSearchClick,
                selected = true,
                icon = { Icon(Icons.Outlined.Search, "") },
                label = { Text(stringResource(R.string.action_search)) },
            )
            NavigationBarItem(
                onClick = onSettingsClick,
                selected = false,
                icon = { Icon(Icons.Outlined.Settings, "") },
                label = { Text(stringResource(R.string.settings_title)) }
            )
        }
    }
}

@Preview
@Composable
fun DefaultPreview() {
    OUILookupTheme {
        SearchScreen(
            onInfoClick = { },
            textFieldState = rememberTextFieldState("Test"),
            list = listOf(
                Oui("AA:AA:AA", "Apple", ""),
                Oui("FF:FF:FF", "Google", "")
            ),
            lookupList = listOf("BB:BB:BB"),
            placeholder = null,
            selectedOui = null,
            onOuiSelected = { }
        )
    }
}

@Preview("Empty list")
@Composable
fun EmptyPreview() {
    OUILookupTheme {
        SearchScreen(
            onInfoClick = { },
            textFieldState = rememberTextFieldState(),
            list = emptyList(),
            lookupList = emptyList(),
            placeholder = UiSearchPlaceholder.NoResults,
            selectedOui = null,
            onOuiSelected = { }
        )
    }
}
