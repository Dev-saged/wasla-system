package dev.saged.grcs.ui.more

import dev.saged.grcs.data.ArText
import dev.saged.grcs.ui.components.AppHeader
import dev.saged.grcs.ui.components.qcard
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.saged.grcs.auth.AuthState
import dev.saged.grcs.data.DataRepo
import dev.saged.grcs.data.Audit
import dev.saged.grcs.data.AuditEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import dev.saged.grcs.ui.theme.GrcsFonts
import dev.saged.grcs.ui.theme.LocalPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AuditPage(auth: AuthState, data: DataRepo, onBack: () -> Unit) {
    val p = LocalPalette.current
    val camps = remember { data.campList(auth) }
    var rows by remember { mutableStateOf<List<AuditEntry>?>(null) }
    var error by remember { mutableStateOf(false) }
    var q by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val fmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }
    LaunchedEffect(Unit) {
        rows = null; error = false
        rows = withContext(Dispatchers.IO) { runCatching { camps.flatMap { c -> Audit.list(auth, c.first, 300) }.sortedByDescending { it.at }.filter { auth.user.role == "admin" || it.at >= System.currentTimeMillis() - 30L * 86_400_000L } }.getOrElse { error = true; emptyList() } }
    }
    Column(Modifier.fillMaxSize()) {
        AppHeader("سجل التغييرات", "", conn = null, onBack = onBack) {
            dev.saged.grcs.ui.components.HeaderBtn(dev.saged.grcs.ui.icons.QIcons.Export, "تصدير") {
                val list = rows.orEmpty().filter { (q.isBlank() || it.userName.contains(q.trim()) || it.targetName.contains(q.trim()) || (Audit.labels[it.action] ?: it.action).contains(q.trim())) }
                scope.launch {
                    val r = withContext(Dispatchers.IO) { data.export.save("سجل-النشاط.xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", data.export.xlsx(list.map { listOf(Audit.labels[it.action] ?: it.action, it.targetName, it.userName, fmt.format(Date(it.at)), it.detail) }, "سجل النشاط", listOf("الإجراء", "الهدف", "المستخدم", "الوقت", "تفاصيل")), list.size) }
                    note = if (r.ok) "تم حفظ ${ArText.records(r.count)}: ${r.name}" else "تعذّر الحفظ"
                }
            }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (auth.user.role == "admin") dev.saged.grcs.ui.components.SearchBox(q, { q = it }, "بحث بالمستخدم أو الإجراء...")
            if (note.isNotEmpty()) Text(note, color = p.mute, fontSize = 12.sp)
            if (error) Text("تعذّر تحميل السجل — تحقق من الاتصال", color = p.danger, fontSize = 13.sp)
            else if (rows == null) Text("جارٍ التحميل…", color = p.mute, fontSize = 13.sp)
            else if (rows!!.isEmpty()) Text("لا نشاط مسجّل", color = p.mute, fontSize = 13.sp)
            val shown = rows?.filter { (q.isBlank() || it.userName.contains(q.trim()) || it.targetName.contains(q.trim()) || (Audit.labels[it.action] ?: it.action).contains(q.trim())) }?.take(200)
            if (shown != null && shown.isEmpty() && rows!!.isNotEmpty()) dev.saged.grcs.ui.components.EmptyState(dev.saged.grcs.ui.icons.Fa.MagnifyingGlass, "لا نتائج", "جرّب كلمات بحث أخرى")
            shown?.forEach { e ->
                Column(Modifier.fillMaxWidth().qcard().padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(Audit.labels[e.action] ?: e.action, color = p.ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text(fmt.format(Date(e.at)), color = p.mute, fontSize = 12.sp)
                    }
                    Text(e.userName.ifEmpty { "—" } + if (e.targetName.isNotEmpty()) " · ${e.targetName}" else "", color = p.mute, fontSize = 12.sp)
                }
            }
        }
    }
}
