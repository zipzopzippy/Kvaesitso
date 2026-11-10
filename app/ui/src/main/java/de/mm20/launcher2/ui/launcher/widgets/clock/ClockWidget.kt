package de.mm20.launcher2.ui.launcher.widgets.clock

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import de.mm20.launcher2.preferences.BatteryStatusVisibility
import de.mm20.launcher2.preferences.ClockWidgetAlignment
import de.mm20.launcher2.preferences.ClockWidgetWeatherPill
import de.mm20.launcher2.preferences.ClockWidgetColors
import de.mm20.launcher2.preferences.ClockWidgetStyle
import de.mm20.launcher2.preferences.ui.ClockWidgetSettings
import de.mm20.launcher2.ui.launcher.widgets.clock.parts.ClockPartText
import de.mm20.launcher2.ui.R
import de.mm20.launcher2.ui.base.LocalTime
import de.mm20.launcher2.ui.component.Banner
import de.mm20.launcher2.ui.component.DismissableBottomSheet
import de.mm20.launcher2.ui.component.preferences.Preference
import de.mm20.launcher2.ui.component.preferences.SwitchPreference
import de.mm20.launcher2.ui.component.preferences.ListPreference
import de.mm20.launcher2.ui.ktx.atTone
import de.mm20.launcher2.ui.launcher.widgets.clock.clocks.AnalogClock
import de.mm20.launcher2.ui.launcher.widgets.clock.clocks.BinaryClock
import de.mm20.launcher2.ui.launcher.widgets.clock.clocks.CustomClock
import de.mm20.launcher2.ui.launcher.widgets.clock.clocks.DigitalClock1
import de.mm20.launcher2.ui.launcher.widgets.clock.clocks.DigitalClock2
import de.mm20.launcher2.ui.launcher.widgets.clock.clocks.OrbitClock
import de.mm20.launcher2.ui.launcher.widgets.clock.clocks.SegmentClock
import de.mm20.launcher2.ui.launcher.widgets.clock.parts.PartProvider
import de.mm20.launcher2.ui.locals.LocalPreferDarkContentOverWallpaper
import de.mm20.launcher2.ui.locals.LocalTimeFormat
import de.mm20.launcher2.ui.settings.clockwidget.ClockWidgetSettingsScreenVM
import de.mm20.launcher2.ui.utils.isTwentyFourHours
import org.koin.compose.koinInject

@Composable
fun ClockWidget(
    modifier: Modifier = Modifier,
    fillScreenHeight: Boolean,
    editMode: Boolean = false,
    /**
     * Whether to render the dock as part of the clock widget. False if the parent renders it separately.
     */
    showDock: Boolean = true,
) {
    val viewModel: ClockWidgetVM = viewModel()
    val context = LocalContext.current
    val compact by viewModel.compactLayout.collectAsState()
    val clockStyle by viewModel.clockStyle.collectAsState()
    val color by viewModel.color.collectAsState()
    val alignment by viewModel.alignment.collectAsState()
    val time = LocalTime.current

    val darkColors =
        color == ClockWidgetColors.Auto && LocalPreferDarkContentOverWallpaper.current || color == ClockWidgetColors.Dark

    // Personal build: plain black / white unless the clock uses theme colours (see MODIFICATIONS.md)
    val useThemeColor by viewModel.useThemeColor.collectAsState()
    val contentColor =
        if (!useThemeColor) {
            if (darkColors) Color.Black else Color.White
        } else if (darkColors) {
            MaterialTheme.colorScheme.primary.atTone(ClockDarkTone)
        } else {
            MaterialTheme.colorScheme.primary.atTone(ClockLightTone)
        }

    // Personal build: text shadow + weather line (see MODIFICATIONS.md)
    val textShadow by viewModel.textShadow.collectAsState()
    val showWeather by viewModel.weather.collectAsState()
    val weatherPill by viewModel.weatherPill.collectAsState()
    val weatherPrecipitation by viewModel.weatherPrecipitation.collectAsState()
    val baseTypography = MaterialTheme.typography
    val clockTypography = remember(baseTypography, textShadow, darkColors) {
        if (textShadow) baseTypography.withClockTextShadow(darkColors) else baseTypography
    }

    LaunchedEffect(time) {
        viewModel.updateTime(time)
    }

    val partProvider by remember { viewModel.getActivePart(context) }.collectAsStateWithLifecycle()
    val weatherSummary by viewModel.weatherSummary.collectAsStateWithLifecycle()
    val weatherForecasts by viewModel.weatherForecasts.collectAsStateWithLifecycle()

    // Personal build: the clock fades in once its settings have loaded (slow right after boot).
    // Remembered out here, so that it only fades on a cold start, not when leaving edit mode.
    val clockVisible = remember { MutableTransitionState(clockStyle != null && compact != null) }
    clockVisible.targetState = clockStyle != null && compact != null

    // Personal build: the last part stays on screen while the dynamic zone animates out
    var shownPartProvider by remember { mutableStateOf(partProvider) }
    if (partProvider != null && partProvider != shownPartProvider) shownPartProvider = partProvider

    AnimatedContent(editMode, label = "ClockWidget") {
        if (it) {
            var configure by remember { mutableStateOf(false) }
            Column {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shadowElevation = 2.dp,
                    tonalElevation = 2.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(24.dp))
                        Text(
                            text = stringResource(id = R.string.preference_screen_clockwidget),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 8.dp),
                            overflow = TextOverflow.Ellipsis,
                            maxLines = 1
                        )
                        IconButton(onClick = {
                            configure = true
                        }) {
                            Icon(
                                painterResource(R.drawable.tune_24px),
                                contentDescription = stringResource(R.string.settings)
                            )
                        }
                    }
                }
                HorizontalDivider()
                ConfigureClockWidgetSheet(expanded = configure, onDismiss = { configure = false })
            }
        } else {
            Column(modifier = modifier) {
                Box(
                    modifier = Modifier
                        .then(if (fillScreenHeight) Modifier.weight(1f) else Modifier)
                        .fillMaxWidth()
                        .padding(horizontal = if (compact == true) 0.dp else 24.dp),
                    contentAlignment = when (alignment) {
                        ClockWidgetAlignment.Center -> Alignment.Center
                        ClockWidgetAlignment.Top -> Alignment.TopCenter
                        else -> Alignment.BottomCenter
                    }
                ) {
                    CompositionLocalProvider(
                        LocalContentColor provides contentColor
                    ) {
                        if (compact == false) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                AnimatedVisibility(
                                    visibleState = clockVisible,
                                    enter = ClockEnterTransition,
                                    exit = ExitTransition.None,
                                ) {
                                    Box(
                                        modifier = Modifier.clickable(
                                            enabled = clockStyle !is ClockWidgetStyle.Empty,
                                            indication = null,
                                            interactionSource = remember { MutableInteractionSource() }
                                        ) {
                                            viewModel.launchClockApp(context)
                                        }
                                    ) {
                                        MaterialTheme(typography = clockTypography) { Clock(clockStyle, false, darkColors) }
                                    }
                                }

                                if (showWeather) {
                                    WeatherGlance(
                                        summary = weatherSummary,
                                        hours = weatherForecasts,
                                        time = time - time % 60_000L,
                                        showPrecipitation = weatherPrecipitation,
                                        modifier = Modifier.padding(bottom = 8.dp),
                                        pill = weatherPill,
                                        themed = useThemeColor,
                                    )
                                }

                                // Personal build: slides in / out like the weather line
                                AnimatedVisibility(
                                    visible = partProvider != null,
                                    enter = ClockLineEnterTransition,
                                    exit = ClockLineExitTransition,
                                ) {
                                    // Personal build: the parts pad themselves, so the pill pads less to match the weather pill
                                    ClockPill(
                                        weatherPill,
                                        useThemeColor,
                                        Modifier.padding(bottom = 8.dp),
                                        contentPadding = PaddingValues(
                                            horizontal = ClockPillDefaults.HorizontalPadding - ClockPartText.paddingSize,
                                            vertical = (ClockPillDefaults.VerticalPadding - ClockPartText.paddingSize).coerceAtLeast(0.dp),
                                        ),
                                    ) {
                                        DynamicZone(
                                            compact = false,
                                            provider = shownPartProvider,
                                        )
                                    }
                                }
                            }
                        }
                        if (compact == true) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(end = 8.dp, bottom = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                if (partProvider != null) {
                                    DynamicZone(
                                        modifier = Modifier.weight(1f),
                                        compact = true,
                                        provider = partProvider,
                                    )
                                }
                                if (clockStyle !is ClockWidgetStyle.Empty) {
                                    Box(
                                        modifier = Modifier
                                            .padding(horizontal = 16.dp)
                                            .height(56.dp)
                                            .width(2.dp)
                                            .background(
                                                LocalContentColor.current
                                            ),
                                    )
                                }
                                AnimatedVisibility(
                                    visibleState = clockVisible,
                                    enter = ClockEnterTransition,
                                    exit = ExitTransition.None,
                                ) {
                                    Box(
                                        modifier = Modifier.clickable(
                                            enabled = clockStyle !is ClockWidgetStyle.Empty,
                                            indication = null,
                                            interactionSource = remember { MutableInteractionSource() }
                                        ) {
                                            viewModel.launchClockApp(context)
                                        }
                                    ) {
                                        MaterialTheme(typography = clockTypography) { Clock(clockStyle, true, darkColors) }
                                    }
                                }
                            }
                        }
                    }
                }
                val dockProvider by viewModel.dockProvider.collectAsState()
                val dockAboveSearchBar by viewModel.dockAboveSearchBar.collectAsState()
                if (dockProvider != null && showDock) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                    ) {
                        dockProvider?.Component(false)
                    }
                    if (fillScreenHeight && !dockAboveSearchBar) {
                        // Equal weight above (clock) and below the dock keeps the dock in the
                        // vertical middle of the screen.
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/**
 * @param darkColors: use dark content color / suited for light backgrounds
 */
@Composable
fun Clock(
    style: ClockWidgetStyle?,
    compact: Boolean,
    darkColors: Boolean = false
) {
    val time = LocalTime.current
    val timeFormat = LocalTimeFormat.current
    val context = LocalContext.current
    val clockSettings: ClockWidgetSettings = koinInject()
    // Personal build: remember the flows, Clock() recomposes every second / minute
    val showSeconds by remember { clockSettings.showSeconds }.collectAsState(initial = false)
    val monospaced by remember { clockSettings.monospaced }.collectAsState(initial = false)
    val useThemeColor by remember { clockSettings.useThemeColor }.collectAsState(initial = false)


    val isTwentyFourHours = timeFormat.isTwentyFourHours(context)

    when (style) {
        is ClockWidgetStyle.Digital1 -> DigitalClock1(
            time = time,
            compact = compact,
            showSeconds = showSeconds,
            twentyFourHours = isTwentyFourHours,
            monospaced = monospaced,
            useThemeColor = useThemeColor,
            darkColors = darkColors,
            style = style,
        )

        is ClockWidgetStyle.Digital2 -> DigitalClock2(
            time = time,
            compact = compact,
            showSeconds = showSeconds,
            twentyFourHours = isTwentyFourHours,
            monospaced = monospaced,
            useThemeColor = useThemeColor,
            darkColors = darkColors,
        )

        is ClockWidgetStyle.Binary -> BinaryClock(
            time = time,
            compact = compact,
            showSeconds = showSeconds,
            twentyFourHours = isTwentyFourHours,
            useThemeColor = useThemeColor,
            darkColors = darkColors,
        )

        is ClockWidgetStyle.Analog -> AnalogClock(
            time,
            compact,
            showSeconds,
            useThemeColor,
            darkColors,
            style
        )

        is ClockWidgetStyle.Orbit -> OrbitClock(
            time = time,
            compact = compact,
            showSeconds = showSeconds,
            twentyFourHours = isTwentyFourHours,
            monospaced = monospaced,
            useThemeColor = useThemeColor,
            darkColors = darkColors,
        )

        is ClockWidgetStyle.Segment -> SegmentClock(
            time = time,
            compact = compact,
            showSeconds = showSeconds,
            twentyFourHours = isTwentyFourHours,
            useThemeColor = useThemeColor,
            darkColors = darkColors,
        )

        is ClockWidgetStyle.Custom -> CustomClock(style, compact, useThemeColor, darkColors)
        is ClockWidgetStyle.Empty -> {}
        else -> {}
    }
}

@Composable
fun DynamicZone(
    modifier: Modifier = Modifier,
    compact: Boolean,
    provider: PartProvider?,
) {
    // Personal build: when the part changes (e.g. music starts), the old one fades out quickly
    // and the new one fades in while the zone (and its pill) resizes. Size changes within a part
    // (a longer title, the alarm countdown) animate too.
    AnimatedContent(
        targetState = provider,
        modifier = modifier.animateContentSize(DynamicZoneSizeSpec),
        contentAlignment = if (compact) Alignment.CenterStart else Alignment.Center,
        // The providers are recreated when the home screen comes back, don't fade between equals
        contentKey = { it?.let { part -> part::class } },
        transitionSpec = {
            (fadeIn(tween(durationMillis = 150, delayMillis = 60)) togetherWith fadeOut(tween(durationMillis = 90)))
                // The size is animated by animateContentSize above, which also clips the old part
                .using(SizeTransform(clip = false) { _, _ -> snap() })
        },
        label = "DynamicZone",
    ) { part ->
        Column {
            part?.Component(compact)
        }
    }
}

private val DynamicZoneSizeSpec = spring<IntSize>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessMedium,
)

private val ClockEnterTransition = fadeIn(tween(durationMillis = 250))

/** Personal build: the weather line and the dynamic zone slide in when they finish loading. */
internal val ClockLineEnterTransition =
    fadeIn(tween(durationMillis = 200, delayMillis = 80)) +
        expandVertically(spring(stiffness = Spring.StiffnessMediumLow), expandFrom = Alignment.Top)
internal val ClockLineExitTransition =
    fadeOut(tween(durationMillis = 120)) +
        shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow), shrinkTowards = Alignment.Top)

@Composable
fun ConfigureClockWidgetSheet(
    expanded: Boolean,
    onDismiss: () -> Unit,
) {
    DismissableBottomSheet(expanded = expanded, onDismissRequest = onDismiss) {
        val viewModel: ClockWidgetSettingsScreenVM = viewModel()
        val compact by viewModel.compact.collectAsState()
        val color by viewModel.color.collectAsState()
        val style by viewModel.clockStyle.collectAsState()
        val fillHeight by viewModel.fillHeight.collectAsState()
        val widgetsOnHome by viewModel.widgetsOnHome.collectAsState()
        val alignment by viewModel.alignment.collectAsState()
        val showSeconds by viewModel.showSeconds.collectAsState()
        val monospaced by viewModel.monospaced.collectAsState()
        val useAccentColor by viewModel.useThemeColor.collectAsState()
        val textShadow by viewModel.textShadow.collectAsState()
        val showWeather by viewModel.weather.collectAsState()
        val weatherPill by viewModel.weatherPill.collectAsState()
        val weatherPrecipitation by viewModel.weatherPrecipitation.collectAsState()
        val parts by viewModel.parts.collectAsState()
        val smartspacer by viewModel.useSmartspacer.collectAsState()

        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .fillMaxWidth()
                .padding(16.dp)
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
            ) {
                ToggleButton(
                    modifier = Modifier.weight(1f),
                    checked = compact == false,
                    onCheckedChange = {
                        if (it) viewModel.setCompact(false)
                    },
                    shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                ) {
                    Icon(
                        painterResource(if (compact == false) R.drawable.check_20px else R.drawable.splitscreen_top_20px),
                        null,
                        modifier = Modifier
                            .padding(end = ToggleButtonDefaults.IconSpacing)
                            .size(ToggleButtonDefaults.IconSize)
                    )
                    Text(text = stringResource(R.string.preference_clockwidget_layout_vertical))
                }
                ToggleButton(
                    modifier = Modifier.weight(1f),
                    checked = compact == true,
                    onCheckedChange = {
                        if (it) viewModel.setCompact(true)
                    },
                    shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                ) {
                    Icon(
                        painterResource(if (compact == true) R.drawable.check_20px else R.drawable.splitscreen_right_20px),
                        null,
                        modifier = Modifier
                            .padding(end = ToggleButtonDefaults.IconSpacing)
                            .size(ToggleButtonDefaults.IconSize)
                    )
                    Text(text = stringResource(R.string.preference_clockwidget_layout_horizontal))
                }
            }

            val availableStyles by viewModel.availableClockStyles.collectAsState()

            if (color != null && compact != null && availableStyles.isNotEmpty()) {
                WatchFaceSelector(
                    styles = availableStyles,
                    compact = compact!!,
                    colors = color!!,
                    themeColors = useAccentColor,
                    selected = style,
                    onSelect = {
                        viewModel.setClockStyle(it)
                    })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
            ) {
                ToggleButton(
                    modifier = Modifier.weight(1f),
                    checked = color == ClockWidgetColors.Auto,
                    onCheckedChange = {
                        if (it) viewModel.setColor(ClockWidgetColors.Auto)
                    },
                    shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                ) {
                    Icon(
                        painterResource(R.drawable.auto_awesome_24dp),
                        contentDescription = null,
                    )
                }
                ToggleButton(
                    modifier = Modifier.weight(1f),
                    checked = color == ClockWidgetColors.Dark,
                    onCheckedChange = {
                        if (it) viewModel.setColor(ClockWidgetColors.Dark)
                    },
                    shapes = ButtonGroupDefaults.connectedMiddleButtonShapes(),
                ) {
                    Icon(
                        painterResource(R.drawable.light_mode_24px),
                        contentDescription = null,
                    )
                }
                ToggleButton(
                    modifier = Modifier.weight(1f),
                    checked = color == ClockWidgetColors.Light,
                    onCheckedChange = {
                        if (it) viewModel.setColor(ClockWidgetColors.Light)
                    },
                    shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                ) {
                    Icon(
                        painterResource(R.drawable.dark_mode_24px),
                        contentDescription = null,
                    )
                }
            }
            OutlinedCard(
                modifier = Modifier.padding(top = 16.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SwitchPreference(
                        title = stringResource(R.string.widget_use_theme_colors),
                        icon = R.drawable.palette_24px,
                        value = useAccentColor,
                        onValueChanged = {
                            viewModel.setUseThemeColor(it)
                        }
                    )
                    // Personal build (see MODIFICATIONS.md)
                    SwitchPreference(
                        title = stringResource(R.string.preference_clock_widget_text_shadow),
                        summary = stringResource(R.string.preference_clock_widget_text_shadow_summary),
                        icon = R.drawable.text_fields_24px,
                        value = textShadow,
                        onValueChanged = { viewModel.setTextShadow(it) }
                    )
                    ListPreference(
                        title = stringResource(R.string.preference_clock_widget_weather_pill),
                        icon = R.drawable.light_mode_24px,
                        items = listOf(
                            stringResource(R.string.preference_clock_widget_weather_pill_none) to ClockWidgetWeatherPill.None,
                            stringResource(R.string.preference_clock_widget_weather_pill_light) to ClockWidgetWeatherPill.Light,
                            stringResource(R.string.preference_clock_widget_weather_pill_dark) to ClockWidgetWeatherPill.Dark,
                        ),
                        value = weatherPill,
                        onValueChanged = { if (it != null) viewModel.setWeatherPill(it) }
                    )
                    AnimatedVisibility(compact == false && style !is ClockWidgetStyle.Custom) {
                        SwitchPreference(
                            title = stringResource(R.string.preference_clock_widget_show_seconds),
                            icon = R.drawable.timer_24px,
                            value = showSeconds,
                            onValueChanged = {
                                viewModel.setShowSeconds(it)
                            }
                        )
                    }
                    AnimatedVisibility(
                        style is ClockWidgetStyle.Digital1 ||
                                style is ClockWidgetStyle.Digital2 ||
                                style is ClockWidgetStyle.Orbit
                    ) {
                        SwitchPreference(
                            title = stringResource(R.string.preference_clock_widget_monospaced),
                            icon = R.drawable._123_24px,
                            value = monospaced,
                            onValueChanged = {
                                viewModel.setMonospaced(it)
                            }
                        )
                    }
                }
            }
            OutlinedCard(
                modifier = Modifier.padding(top = 16.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SwitchPreference(
                        title = stringResource(R.string.preference_clock_widget_fill_height),
                        summary = stringResource(
                            if (widgetsOnHome == false) R.string.preference_clock_widget_fill_height_summary_no_widgets
                            else R.string.preference_clock_widget_fill_height_summary
                        ),
                        icon = R.drawable.fit_page_height_24px,
                        value = fillHeight == true || widgetsOnHome == false,
                        onValueChanged = {
                            viewModel.setFillHeight(it)
                        },
                        enabled = widgetsOnHome == true,
                    )
                    var showDropdown by remember { mutableStateOf(false) }
                    Preference(
                        title = stringResource(R.string.preference_clock_widget_alignment),
                        summary = when (alignment) {
                            ClockWidgetAlignment.Top -> stringResource(R.string.preference_clock_widget_alignment_top)
                            ClockWidgetAlignment.Center -> stringResource(R.string.preference_clock_widget_alignment_center)
                            else -> stringResource(R.string.preference_clock_widget_alignment_bottom)
                        },
                        icon = when (alignment) {
                            ClockWidgetAlignment.Top -> R.drawable.align_vertical_top_24px
                            ClockWidgetAlignment.Center -> R.drawable.align_vertical_center_24px
                            else -> R.drawable.align_vertical_bottom_24px
                        },
                        onClick = {
                            showDropdown = true
                        },
                        enabled = fillHeight == true,
                    )
                    DropdownMenuPopup(
                        expanded = showDropdown,
                        onDismissRequest = { showDropdown = false }) {
                        DropdownMenuGroup(
                            shapes = MenuDefaults.groupShapes(),
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                        ) {
                            SelectableDropdownMenuItem(
                                shapes = MenuDefaults.itemShape(0, 3),
                                selected = alignment == ClockWidgetAlignment.Top,
                                selectedLeadingIcon = {
                                    Icon(
                                        painterResource(R.drawable.check_24px),
                                        null
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        painterResource(R.drawable.align_vertical_top_24px),
                                        null
                                    )
                                },
                                text = { Text(stringResource(R.string.preference_clock_widget_alignment_top)) },
                                onClick = {
                                    viewModel.setAlignment(ClockWidgetAlignment.Top)
                                    showDropdown = false
                                }
                            )
                            SelectableDropdownMenuItem(
                                shapes = MenuDefaults.itemShape(1, 3),
                                selected = alignment == ClockWidgetAlignment.Center,
                                selectedLeadingIcon = {
                                    Icon(
                                        painterResource(R.drawable.check_24px),
                                        null
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        painterResource(R.drawable.align_vertical_center_24px),
                                        null
                                    )
                                },
                                text = { Text(stringResource(R.string.preference_clock_widget_alignment_center)) },
                                onClick = {
                                    viewModel.setAlignment(ClockWidgetAlignment.Center)
                                    showDropdown = false
                                })
                            SelectableDropdownMenuItem(
                                shapes = MenuDefaults.itemShape(2, 3),
                                selected = alignment == ClockWidgetAlignment.Bottom,
                                selectedLeadingIcon = {
                                    Icon(
                                        painterResource(R.drawable.check_24px),
                                        null
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        painterResource(R.drawable.align_vertical_bottom_24px),
                                        null
                                    )
                                },
                                text = { Text(stringResource(R.string.preference_clock_widget_alignment_bottom)) },
                                onClick = {
                                    viewModel.setAlignment(ClockWidgetAlignment.Bottom)
                                    showDropdown = false
                                })
                        }
                    }
                }
            }
            Text(
                modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.secondary,
                text = stringResource(R.string.preference_clockwidget_dynamic_zone)
            )
            OutlinedCard(
                modifier = Modifier,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Personal build: not ranked with the parts below, it always shows above them
                    SwitchPreference(
                        title = stringResource(R.string.preference_clock_widget_weather),
                        summary = stringResource(R.string.preference_clock_widget_weather_summary),
                        icon = R.drawable.light_mode_24px,
                        value = showWeather,
                        onValueChanged = { viewModel.setWeather(it) }
                    )
                    AnimatedVisibility(showWeather) {
                        SwitchPreference(
                            title = stringResource(R.string.preference_clock_widget_weather_precipitation),
                            summary = stringResource(R.string.preference_clock_widget_weather_precipitation_summary),
                            icon = R.drawable.water_drop_24px_filled,
                            value = weatherPrecipitation,
                            onValueChanged = { viewModel.setWeatherPrecipitation(it) }
                        )
                    }
                    if (smartspacer == true) {
                        Banner(
                            modifier = Modifier.padding(16.dp),
                            text = stringResource(R.string.preference_clockwidget_smartspacer),
                            icon = R.drawable.info_24px,
                            primaryAction = {
                                Button(
                                    onClick = {
                                        viewModel.disableSmartspacer()
                                    }
                                ) {
                                    Text(stringResource(R.string.turn_off))
                                }
                            }
                        )
                    }
                    if (smartspacer == false) {
                        SwitchPreference(
                            title = stringResource(R.string.preference_clockwidget_date_part),
                            summary = stringResource(R.string.preference_clockwidget_date_part_summary),
                            icon = R.drawable.today_24px,
                            value = parts?.date == true,
                            onValueChanged = {
                                viewModel.setDatePart(it)
                            }
                        )
                        SwitchPreference(
                            title = stringResource(R.string.preference_clockwidget_music_part),
                            summary = stringResource(R.string.preference_clockwidget_music_part_summary),
                            icon = R.drawable.music_note_24px,
                            value = parts?.music == true,
                            onValueChanged = {
                                viewModel.setMusicPart(it)
                            }
                        )
                        SwitchPreference(
                            title = stringResource(R.string.preference_clockwidget_alarm_part),
                            summary = stringResource(R.string.preference_clockwidget_alarm_part_summary),
                            icon = R.drawable.alarm_24px,
                            value = parts?.alarm == true,
                            onValueChanged = {
                                viewModel.setAlarmPart(it)
                            }
                        )
                        ListPreference(
                            title = stringResource(R.string.preference_clockwidget_battery_part),
                            icon = R.drawable.battery_full_24px,
                            value = parts?.battery,
                            onValueChanged = {
                                    if (it != null) viewModel.setBatteryPart(it)
                            },
                            items = listOf(
                                stringResource(R.string.preference_clockwidget_battery_part_hide) to BatteryStatusVisibility.Hide,
                                stringResource(R.string.preference_clockwidget_battery_part_show) to BatteryStatusVisibility.Show,
                                stringResource(R.string.preference_clockwidget_battery_part_always_show) to BatteryStatusVisibility.Always
                            )
                        )
                    }
                }
            }
        }
    }
}
