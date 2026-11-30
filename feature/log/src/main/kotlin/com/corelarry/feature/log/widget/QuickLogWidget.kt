package com.corelarry.feature.log.widget

import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Button
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.text.Text
import com.corelarry.data.EntryLogger
import com.corelarry.data.repo.TrackerRepository
import com.corelarry.model.Tracker
import com.corelarry.model.TrackerSource
import com.corelarry.model.TrackerType
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun trackers(): TrackerRepository
    fun logger(): EntryLogger
}

private val TrackerIdKey = ActionParameters.Key<Long>("trackerId")

private val QUICK_TYPES = setOf(TrackerType.BOOLEAN, TrackerType.COUNT, TrackerType.DURATION, TrackerType.STATE)

/** Home-screen widget: one button per quick-loggable tracker. A tap logs an event (or toggles a state). */
class QuickLogWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entry = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
        val items: List<Tracker> = entry.trackers().getAll()
            .filter { it.type in QUICK_TYPES && it.source == TrackerSource.MANUAL }

        provideContent {
            GlanceTheme {
                Column(
                    modifier = GlanceModifier.fillMaxSize().padding(8.dp)
                        .background(GlanceTheme.colors.widgetBackground),
                ) {
                    if (items.isEmpty()) {
                        Text("Add a yes/no, count or state tracker in Core Larry")
                    } else {
                        LazyColumn {
                            items(items) { t ->
                                Button(
                                    text = if (t.type == TrackerType.DURATION || t.type == TrackerType.STATE) "${t.name} (start / stop)" else t.name,
                                    onClick = actionRunCallback<LogEntryAction>(actionParametersOf(TrackerIdKey to t.id)),
                                    modifier = GlanceModifier.fillMaxWidth().padding(vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

class LogEntryAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val trackerId = parameters[TrackerIdKey] ?: return
        val entry = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java)
        val tracker = entry.trackers().getById(trackerId) ?: return
        entry.logger().quickLog(tracker)
    }
}

class QuickLogWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickLogWidget()
}
