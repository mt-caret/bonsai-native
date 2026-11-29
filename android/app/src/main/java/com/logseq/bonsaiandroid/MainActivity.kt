package com.logseq.bonsaiandroid

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // The window is drawn edge to edge (forced from targetSdk 35 on anyway); the OCaml
        // root keeps its content clear of the system bars through window_insets. The theme
        // is light whatever the system's, so the bars get dark icons.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    BonsaiApp(activity = this)
                }
            }
        }
    }
}

// The one OCaml root the shell shows: it draws the whole window.
private const val ROOT_ID = "app"

// What the system UI covers of the window: the status and navigation bars and the
// display cutout. The keyboard is left out: the root is kept above it instead.
private val rootInsets: WindowInsets
    @Composable get() = WindowInsets.systemBars.union(WindowInsets.displayCutout)

@Composable
private fun BonsaiApp(activity: ComponentActivity) {
    val padding = rootInsets.asPaddingValues()
    val layoutDirection = LocalLayoutDirection.current
    val insets = WindowInsetsDp(
        top = padding.calculateTopPadding().value,
        start = padding.calculateStartPadding(layoutDirection).value,
        bottom = padding.calculateBottomPadding().value,
        end = padding.calculateEndPadding(layoutDirection).value,
    )
    // One state for the life of the composition, never re-keyed: a click handler that
    // Compose has not replaced since an earlier composition (seen with Material3's Tab)
    // must still write the tree that is shown.
    var treeJson by remember {
        BonsaiAndroidNative.setWindowInsets(insets)
        mutableStateOf(BonsaiAndroidNative.render(activity, ROOT_ID))
    }

    fun refresh() {
        treeJson = BonsaiAndroidNative.render(activity, ROOT_ID)
    }

    // Insets that OCaml has not seen yet: tell it, then render with them.
    LaunchedEffect(insets) {
        if (BonsaiAndroidNative.setWindowInsets(insets)) refresh()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            // Above the keyboard, as adjustResize kept a window. The navigation bar it
            // covers is already part of the insets.
            .windowInsetsPadding(WindowInsets.ime.exclude(WindowInsets.navigationBars))
            // Without the library the static tree cannot apply the insets: the shell does.
            .then(
                if (BonsaiAndroidNative.isNativeLoaded) Modifier
                else Modifier.windowInsetsPadding(rootInsets),
            ),
    ) {
        BonsaiNode(
            demoId = ROOT_ID,
            node = JSONObject(treeJson),
            refresh = ::refresh,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BonsaiNode(demoId: String, node: JSONObject, refresh: () -> Unit) {
    val modifiers = node.optJSONArray("modifiers")
    BonsaiModifierWrappers(demoId = demoId, modifiers = modifiers, index = 0, refresh = refresh) {
        BonsaiNodeContent(
            demoId = demoId,
            node = node,
            modifier = modifiers.toLayoutModifier(),
            refresh = refresh,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BonsaiModifierWrappers(
    demoId: String,
    modifiers: JSONArray?,
    index: Int,
    refresh: () -> Unit,
    content: @Composable () -> Unit,
) {
    if (modifiers == null || index >= modifiers.length()) {
        content()
        return
    }

    val item = modifiers.getJSONObject(index)
    when (item.getString("type")) {
        "searchable" -> {
            val eventId = item.getInt("eventId")
            var value by remember(eventId, item.optString("text")) {
                mutableStateOf(item.optString("text"))
            }
            Column {
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = value,
                    singleLine = true,
                    placeholder = { Text("Search") },
                    onValueChange = {
                        value = it
                        BonsaiAndroidNative.dispatchChange(demoId, eventId, it)
                        refresh()
                    },
                )
                Spacer(modifier = Modifier.height(8.dp))
                BonsaiModifierWrappers(demoId, modifiers, index + 1, refresh, content)
            }
        }
        "toolbar" -> {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val items = item.getJSONArray("items")
                    for (itemIndex in 0 until items.length()) {
                        val toolbarItem = items.getJSONObject(itemIndex)
                        TextButton(
                            onClick = {
                                BonsaiAndroidNative.dispatchClick(
                                    demoId,
                                    toolbarItem.getInt("eventId"),
                                )
                                refresh()
                            },
                        ) {
                            Text(toolbarItem.getString("title"))
                        }
                    }
                }
                BonsaiModifierWrappers(demoId, modifiers, index + 1, refresh, content)
            }
        }
        "sheet" -> {
            BonsaiModifierWrappers(demoId, modifiers, index + 1, refresh, content)
            if (item.optBoolean("isPresented", false)) {
                ModalBottomSheet(
                    onDismissRequest = {
                        if (!item.isNull("dismissEventId")) {
                            BonsaiAndroidNative.dispatchClick(
                                demoId,
                                item.getInt("dismissEventId"),
                            )
                        }
                        refresh()
                    },
                ) {
                    BonsaiNode(demoId, item.getJSONObject("content"), refresh)
                }
            }
        }
        else -> BonsaiModifierWrappers(demoId, modifiers, index + 1, refresh, content)
    }
}

@Composable
private fun BonsaiNodeContent(
    demoId: String,
    node: JSONObject,
    modifier: Modifier,
    refresh: () -> Unit,
) {
    when (node.getString("type")) {
        "text" -> Text(text = node.getString("text"), modifier = modifier)
        "button" -> {
            val eventId = node.getInt("eventId")
            Button(
                modifier = modifier,
                onClick = {
                    BonsaiAndroidNative.dispatchClick(demoId, eventId)
                    refresh()
                },
            ) {
                Text(node.getString("text"))
            }
        }
        "textField" -> {
            val eventId = node.getInt("eventId")
            var value by remember(node.optString("text")) { mutableStateOf(node.optString("text")) }
            OutlinedTextField(
                modifier = modifier,
                value = value,
                placeholder = node.optString("placeholder").takeIf { it.isNotBlank() }?.let { { Text(it) } },
                onValueChange = {
                    value = it
                    BonsaiAndroidNative.dispatchChange(demoId, eventId, it)
                    refresh()
                },
            )
        }
        "vstack" -> {
            Column(
                modifier = modifier,
                verticalArrangement = Arrangement.spacedBy(node.optDouble("spacing", 0.0).dp),
            ) {
                val children = node.getJSONArray("children")
                for (index in 0 until children.length()) {
                    BonsaiNode(demoId, children.getJSONObject(index), refresh)
                }
            }
        }
        "hstack" -> {
            Row(
                modifier = modifier,
                horizontalArrangement = Arrangement.spacedBy(node.optDouble("spacing", 0.0).dp),
            ) {
                val children = node.getJSONArray("children")
                for (index in 0 until children.length()) {
                    BonsaiNode(demoId, children.getJSONObject(index), refresh)
                }
            }
        }
        "scrollView" -> {
            Column(modifier = modifier.verticalScroll(rememberScrollState())) {
                BonsaiNode(demoId, node.getJSONObject("child"), refresh)
            }
        }
        "list" -> {
            LazyColumn(modifier = modifier) {
                items(node.getJSONArray("rows").objects(), key = { it.getString("key") }) {
                    BonsaiNode(demoId, it.getJSONObject("node"), refresh)
                }
            }
        }
        "navigationStack" -> {
            Column(modifier = modifier) {
                val children = node.getJSONArray("children")
                for (index in 0 until children.length()) {
                    BonsaiNode(demoId, children.getJSONObject(index), refresh)
                }
            }
        }
        "image" -> Text(text = node.getString("name"), modifier = modifier)
        "customView" -> Text(text = node.getString("kind"), modifier = modifier)
        "tabRow" -> {
            val tabs = node.getJSONArray("tabs").objects()
            val selected = node.optInt("selected", -1)
            if (tabs.isNotEmpty()) {
                TabRow(
                    selectedTabIndex = selected.coerceIn(0, tabs.lastIndex),
                    modifier = modifier,
                    indicator = { positions ->
                        // none for an index outside the tabs (the default would throw)
                        if (selected in positions.indices) {
                            TabRowDefaults.SecondaryIndicator(
                                with(TabRowDefaults) { Modifier.tabIndicatorOffset(positions[selected]) },
                            )
                        }
                    },
                ) {
                    tabs.forEachIndexed { index, tab ->
                        val eventId = tab.getInt("eventId")
                        Tab(
                            selected = index == selected,
                            onClick = {
                                BonsaiAndroidNative.dispatchClick(demoId, eventId)
                                refresh()
                            },
                            text = { Text(tab.getString("title")) },
                        )
                    }
                }
            }
        }
    }
}

private fun JSONArray?.toLayoutModifier(): Modifier {
    var modifier: Modifier = Modifier
    if (this == null) return modifier
    forEachObject { item ->
        when (item.getString("type")) {
            "padding" -> {
                modifier = modifier.padding(
                    start = item.optDouble("start", 0.0).dp,
                    top = item.optDouble("top", 0.0).dp,
                    end = item.optDouble("end", 0.0).dp,
                    bottom = item.optDouble("bottom", 0.0).dp,
                )
            }
            "frame" -> {
                if (!item.isNull("width")) modifier = modifier.width(item.getDouble("width").dp)
                if (!item.isNull("height")) modifier = modifier.height(item.getDouble("height").dp)
            }
        }
    }
    return modifier
}

private fun JSONArray.forEachObject(f: (JSONObject) -> Unit) {
    for (index in 0 until length()) f(getJSONObject(index))
}

private fun JSONArray.objects(): List<JSONObject> =
    buildList {
        forEachObject { add(it) }
    }
