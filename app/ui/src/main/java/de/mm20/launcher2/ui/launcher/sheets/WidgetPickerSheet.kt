package de.mm20.launcher2.ui.launcher.sheets

import android.app.Activity
import android.app.ActivityOptions
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.util.Log
import android.widget.RemoteViews
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DockedSearchBar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import de.mm20.launcher2.ktx.isAtLeastApiLevel
import de.mm20.launcher2.ui.R
import de.mm20.launcher2.ui.component.DismissableBottomSheet
import de.mm20.launcher2.ui.ktx.animateShapeAsState
import de.mm20.launcher2.ui.launcher.widgets.WidgetSpans
import de.mm20.launcher2.ui.launcher.widgets.spans
import kotlin.math.roundToInt

class BindAndConfigureAppWidgetActivity : Activity() {
    private lateinit var appWidgetHost: AppWidgetHost
    private lateinit var appWidgetManager: AppWidgetManager

    private var appWidgetId: Int? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appWidgetHost = AppWidgetHost(this, 44203)
        appWidgetManager = AppWidgetManager.getInstance(this)

        val appWidgetProviderInfo = intent.getParcelableExtra<AppWidgetProviderInfo>(
            ExtraAppWidgetProviderInfo
        )
        if (appWidgetProviderInfo == null) {
            Log.e("MM20", "No app widget provider info provided, canceling")
            finish()
            return
        }

        val widgetId = appWidgetHost.allocateAppWidgetId().also {
            appWidgetId = it
        }

        val canBind =
            appWidgetManager.bindAppWidgetIdIfAllowed(
                widgetId,
                appWidgetProviderInfo.profile,
                appWidgetProviderInfo.provider,
                null
            )

        if (canBind) {
            configureAppWidget(appWidgetProviderInfo, widgetId)
        } else {
            startActivityForResult(
                Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                    putExtra(
                        AppWidgetManager.EXTRA_APPWIDGET_PROVIDER,
                        appWidgetProviderInfo.provider
                    )
                    putExtra(
                        AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE,
                        appWidgetProviderInfo.profile
                    )
                }, RequestCodeBind
            )
        }
    }

    private fun configureAppWidget(widget: AppWidgetProviderInfo, appWidgetId: Int) {
        if (widget.configure != null) {
            appWidgetHost.startAppWidgetConfigureActivityForResult(
                this,
                appWidgetId,
                0,
                RequestCodeConfigure,
                getConfigurationOptions(),
            )
        } else {
            finishWithResult(appWidgetId)
        }
    }

    private fun getConfigurationOptions(): Bundle? {
        if (Build.VERSION.SDK_INT < 34) {
            return null
        }
        return ActivityOptions.makeBasic()
            .setPendingIntentBackgroundActivityStartMode(
                ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
            )
            .toBundle()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            RequestCodeBind -> {
                val appWidgetId = appWidgetId
                if (appWidgetId == null) {
                    Log.e("MM20", "No app widget id provided, canceling")
                    cancel()
                    return
                }
                if (resultCode == RESULT_OK) {
                    val widget = appWidgetManager.getAppWidgetInfo(appWidgetId)
                    configureAppWidget(widget, appWidgetId)
                } else {
                    Log.w("MM20", "Widget binding was canceled, widget will not be added")
                    appWidgetHost.deleteAppWidgetId(appWidgetId)
                    cancel()
                }
            }

            RequestCodeConfigure -> {
                val appWidgetId = appWidgetId
                if (appWidgetId == null) {
                    Log.e("MM20", "No app widget id provided, canceling")
                    cancel()
                    return
                }
                if (resultCode == RESULT_OK) {
                    finishWithResult(appWidgetId)
                } else {
                    appWidgetHost.deleteAppWidgetId(appWidgetId)
                    Log.w("MM20", "Widget configuration was canceled, widget will not be added")
                    cancel()
                }
            }

            else -> {
                Log.w("MM20", "Unknown request code $requestCode")
                cancel()
            }
        }
    }

    private fun finishWithResult(widgetId: Int) {
        val data = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        data.putExtra(
            ExtraAppWidgetProviderInfo,
            intent.getParcelableExtra<AppWidgetProviderInfo>(ExtraAppWidgetProviderInfo)
        )
        setResult(RESULT_OK, data)
        appWidgetId = null
        finish()
    }

    private fun cancel() {
        setResult(RESULT_CANCELED)
        finish()
    }

    companion object {
        const val RequestCodeConfigure = 1
        const val RequestCodeBind = 2
        const val ExtraAppWidgetProviderInfo = "extra_app_widget_provider_info"
    }
}

data class BoundAppWidget(
    val appWidgetId: Int,
    val info: AppWidgetProviderInfo,
)

private class BindAndConfigureAppWidgetContract : ActivityResultContract<AppWidgetProviderInfo, BoundAppWidget?>() {
    override fun createIntent(context: Context, input: AppWidgetProviderInfo): Intent {
        return Intent(context, BindAndConfigureAppWidgetActivity::class.java).apply {
            putExtra(BindAndConfigureAppWidgetActivity.ExtraAppWidgetProviderInfo, input)
        }
    }

    override fun parseResult(resultCode: Int, intent: Intent?): BoundAppWidget? {
        if (resultCode != Activity.RESULT_OK) {
            Log.e("MM20", "Widget result was not OK")
            return null
        }
        val widgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID)
        val widgetProviderInfo = intent?.extras?.getParcelable<AppWidgetProviderInfo>(
            BindAndConfigureAppWidgetActivity.ExtraAppWidgetProviderInfo
        )
        if (widgetId == null || widgetProviderInfo == null) {
            Log.e(
                "MM20",
                "Could not parse widget result: widgetId=$widgetId, widgetProviderInfo=$widgetProviderInfo"
            )
            return null
        }
        return BoundAppWidget(widgetId, widgetProviderInfo)
    }
}

// Cell grid the picked widget will be placed in; used for the size labels and previews.
data class WidgetGridSpec(
    val columns: Int,
    val cellSize: Dp,
)

private val MaxPreviewHeight = 200.dp

@Composable
fun WidgetPickerSheet(
    expanded: Boolean,
    onWidgetSelected: (BoundAppWidget) -> Unit,
    onDismiss: () -> Unit,
    gridSpec: WidgetGridSpec? = null,
) {

    DismissableBottomSheet(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        val context = LocalContext.current
        val density = LocalDensity.current
        val viewModel: WidgetPickerSheetVM = viewModel(factory = WidgetPickerSheetVM.Factory)

        val bindAppWidgetStarter =
            rememberLauncherForActivityResult(BindAndConfigureAppWidgetContract()) {
                if (it != null) {
                    onWidgetSelected(it)
                    onDismiss()
                }
            }

        val xs = MaterialTheme.shapes.extraSmall
        val md = MaterialTheme.shapes.medium

        val topShape = md.copy(
            bottomStart = xs.bottomStart,
            bottomEnd = xs.bottomEnd,
        )
        val bottomShape = md.copy(
            topStart = xs.topStart,
            topEnd = xs.topEnd,
        )
        val middleShape = xs
        val singleShape = md

        val appWidgetGroups by viewModel.appWidgetGroups.collectAsState(emptyList())
        val expandAllGroups by viewModel.expandAllGroups.collectAsState(false)

        val colorSurface = MaterialTheme.colorScheme.surfaceContainerLow

        val query by viewModel.searchQuery.collectAsState("")

        var selected by remember { mutableStateOf<AppWidgetProviderInfo?>(null) }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                bottom = WindowInsets.navigationBars.asPaddingValues()
                    .calculateBottomPadding() + 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            stickyHeader {
                DockedSearchBar(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0.5f to colorSurface,
                                    0.5f to colorSurface.copy(alpha = 0f),
                                )
                            )
                        }
                        .padding(bottom = 16.dp),
                    expanded = false,
                    onExpandedChange = {},
                    inputField = {
                        SearchBarDefaults.InputField(
                            leadingIcon = {
                                Icon(
                                    painterResource(R.drawable.search_24px),
                                    contentDescription = null
                                )
                            },
                            trailingIcon = {
                                if (query.isNotEmpty()) {
                                    IconButton(
                                        modifier = Modifier.offset(16.dp),
                                        onClick = { viewModel.search("") }
                                    ) {
                                        Icon(painterResource(R.drawable.close_24px), null)
                                    }
                                }
                            },
                            onSearch = {},
                            expanded = false,
                            onExpandedChange = {},
                            query = query,
                            onQueryChange = {
                                viewModel.search(it)
                            },
                            placeholder = {
                                Text(stringResource(R.string.search_bar_placeholder))
                            },
                        )
                    }
                ) {
                }
            }
            for (group in appWidgetGroups) {
                val expanded = viewModel.expandedGroup.value == group.packageName || expandAllGroups
                item(
                    key = group.packageName,
                ) {
                    val shape by animateShapeAsState(
                        if (expanded && group.widgets.isNotEmpty()) topShape else singleShape
                    )
                    val icon = remember(group.packageName) {
                        try {
                            context.packageManager.getApplicationIcon(group.packageName)
                        } catch (e: PackageManager.NameNotFoundException) {
                            null
                        }
                    }
                    Row(
                        modifier = Modifier
                            .padding(top = 7.dp)
                            .clip(shape)
                            .background(MaterialTheme.colorScheme.surfaceBright)
                            .clickable(enabled = !expandAllGroups) {
                                viewModel.toggleGroup(group.packageName)
                            }
                            .padding(horizontal = 16.dp, vertical = 16.dp)
                            .animateItem(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context).data(icon).crossfade(false).build(),
                            contentDescription = null,
                            modifier = Modifier
                                .size(24.dp),

                            )
                        Column(
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = group.appName,
                                color = MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = pluralStringResource(R.plurals.widget_picker_widget_count, group.widgets.size, group.widgets.size),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        val rotate by animateFloatAsState(
                            if (expanded) 180f else 0f, label = "expandIcon"
                        )
                        if (!expandAllGroups) {
                            Icon(
                                modifier = Modifier.rotate(rotate),
                                painter = painterResource(R.drawable.keyboard_arrow_down_24px),
                                contentDescription = null
                            )
                        }
                    }
                }
                if (expanded) {
                    itemsIndexed(
                        group.widgets,
                        key = { _, it -> it }
                    ) { i, it ->
                        val shape = if (i == group.widgets.lastIndex) bottomShape else middleShape
                        val isSelected = selected?.provider == it.provider && selected?.profile == it.profile
                        val spans = remember(it, gridSpec) {
                            gridSpec?.let { spec ->
                                it.spans(with(density) { spec.cellSize.toPx() }, spec.columns)
                            }
                        }
                        val icon = remember(it.provider) {
                            it.loadIcon(context, (160f * density.density).roundToInt())
                        }
                        Column(
                            modifier = Modifier
                                .animateItem()
                                .fillMaxWidth()
                                .clip(shape)
                                .background(MaterialTheme.colorScheme.surfaceBright)
                                .clickable {
                                    selected = if (isSelected) null else it
                                }
                        ) {
                            WidgetPreview(
                                info = it,
                                size = previewSize(it, spans, gridSpec),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(16.dp),
                            )

                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AsyncImage(
                                    model = icon,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .padding(end = 16.dp)
                                        .size(24.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = it.loadLabel(context.packageManager),
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (spans != null) {
                                        Text(
                                            text = stringResource(R.string.widget_size, spans.width, spans.height),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isAtLeastApiLevel(31)) {
                                        val description = it.loadDescription(context)
                                        if (!description.isNullOrBlank()) {
                                            Text(
                                                description.toString(),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                if (it.profile != Process.myUserHandle()) {
                                    Icon(
                                        modifier = Modifier
                                            .padding(start = 16.dp)
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.tertiaryContainer)
                                            .padding(4.dp),
                                        painter = painterResource(R.drawable.enterprise_24px),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                            AnimatedVisibility(isSelected) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                    contentAlignment = Alignment.CenterEnd,
                                ) {
                                    Button(
                                        contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                                        onClick = { bindAppWidgetStarter.launch(it) },
                                    ) {
                                        Icon(
                                            painterResource(R.drawable.add_20px),
                                            contentDescription = null,
                                            modifier = Modifier
                                                .padding(end = ButtonDefaults.IconSpacing)
                                                .size(ButtonDefaults.IconSize),
                                        )
                                        Text(stringResource(R.string.widget_picker_add))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun previewSize(
    info: AppWidgetProviderInfo,
    spans: WidgetSpans?,
    gridSpec: WidgetGridSpec?,
): DpSize {
    if (spans != null && gridSpec != null) {
        return DpSize(gridSpec.cellSize * spans.width, gridSpec.cellSize * spans.height)
    }
    return with(LocalDensity.current) {
        DpSize(info.minWidth.toDp(), info.minHeight.toDp())
    }
}

// Renders the provider's preview layout like the stock picker, falling back to its preview image or icon.
@Composable
private fun WidgetPreview(
    info: AppWidgetProviderInfo,
    size: DpSize,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        val scale = minOf(1f, maxWidth / size.width, MaxPreviewHeight / size.height)
        Box(
            modifier = Modifier.size(size * scale),
            contentAlignment = Alignment.Center,
        ) {
            if (isAtLeastApiLevel(31) && info.previewLayout != 0) {
                AndroidView(
                    modifier = Modifier
                        .requiredSize(size)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        },
                    factory = {
                        AppWidgetHostView(it).apply {
                            setAppWidget(AppWidgetManager.INVALID_APPWIDGET_ID, info)
                            updateAppWidget(RemoteViews(info.provider.packageName, info.previewLayout))
                        }
                    },
                )
            } else {
                val image = remember(info.provider) {
                    info.loadPreviewImage(context, (160f * density.density).roundToInt())
                        ?: info.loadIcon(context, (160f * density.density).roundToInt())
                }
                AsyncImage(
                    modifier = Modifier.matchParentSize(),
                    model = image,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                )
            }
            // Previews are pictures; keep their views from taking taps meant for the list item.
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) awaitPointerEvent()
                        }
                    }
            )
        }
    }
}
