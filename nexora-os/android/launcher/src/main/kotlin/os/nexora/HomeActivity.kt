package os.nexora

import android.Manifest
import android.appwidget.*
import android.content.*
import android.content.pm.PackageManager
import android.os.*
import androidx.activity.*
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.*

class HomeActivity : ComponentActivity() {
    lateinit var sys: SystemControls; lateinit var ai: Assistant
    val widgetHost by lazy { AppWidgetHost(applicationContext, 7) }; val widgets by lazy { AppWidgetManager.getInstance(this) }
    var homePress by mutableIntStateOf(0); var widgetIds by mutableStateOf<List<Int>>(emptyList()); private var pendingWidget = -1
    private val micAsk = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) ai.onMicAllowed() else ai.onMicDenied() }
    private val bindAsk = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { if (it.resultCode == RESULT_OK) configure(pendingWidget) else dropWidget(pendingWidget) }

    override fun onCreate(b: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(0), SystemBarStyle.dark(0)); super.onCreate(b)
        pendingWidget = b?.getInt("widget", -1) ?: -1
        sys = SystemControls(this); ai = Assistant(this, sys) { micAsk.launch(Manifest.permission.RECORD_AUDIO) }; widgetIds = nexora.prefs.widgets.filter { widgets.getAppWidgetInfo(it) != null }
        setContent { Home(this) }
    }
    override fun onSaveInstanceState(o: Bundle) { super.onSaveInstanceState(o); o.putInt("widget", pendingWidget) }
    override fun onStart() { super.onStart(); runCatching { widgetHost.startListening() }; sys.start(); nexora.scope.launch { quiet() } }
    override fun onResume() { super.onResume(); sys.refresh(); ai.resume() }
    override fun onPause() { ai.pause(); super.onPause() }
    override fun onStop() { super.onStop(); runCatching { widgetHost.stopListening() }; sys.stop(); if (nexora.prefs.dirty) nexora.scope.launch { quiet() } }
    override fun onDestroy() { ai.close(); super.onDestroy() }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); homePress++ }
    private suspend fun quiet() { try { nexora.sync() } catch (_: CloudException) { } }

    fun addWidget(p: AppWidgetProviderInfo) {
        pendingWidget = widgetHost.allocateAppWidgetId()
        if (widgets.bindAppWidgetIdIfAllowed(pendingWidget, p.profile, p.provider, null)) configure(pendingWidget)
        else bindAsk.launch(Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingWidget).putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, p.provider).putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, p.profile))
    }
    private fun configure(id: Int) { val i = widgets.getAppWidgetInfo(id) ?: return; if (i.configure == null) saveWidgets(widgetIds + id) else try { widgetHost.startAppWidgetConfigureActivityForResult(this, id, 0, 40, null) } catch (e: Exception) { saveWidgets(widgetIds + id) } }
    @Deprecated("Imposé par AppWidgetHost") override fun onActivityResult(q: Int, r: Int, d: Intent?) { super.onActivityResult(q, r, d); if (q == 40) { val id = d?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, pendingWidget) ?: pendingWidget; if (r == RESULT_OK) saveWidgets(widgetIds + id) else dropWidget(id) } }
    fun dropWidget(id: Int) { if (id != -1) widgetHost.deleteAppWidgetId(id); saveWidgets(widgetIds - id) }
    private fun saveWidgets(l: List<Int>) { widgetIds = l.distinct(); nexora.prefs.widgets = widgetIds }
    fun micAllowed() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
}
