package com.ws.office

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile

private val Navy = Color(0xFF111827)
private val Blue = Color(0xFF2563EB)
private val Pale = Color(0xFFF3F6FB)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme(colorScheme = lightColorScheme(primary = Blue, background = Pale)) { OfficeHome() } }
    }
}

@Composable
private fun OfficeHome() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var uri by remember { mutableStateOf<Uri?>(null) }
    var name by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("جاهز لفتح ملفاتك") }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        if (picked != null) {
            uri = picked
            runCatching { context.contentResolver.takePersistableUriPermission(picked, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
            name = DocumentFile.fromSingleUri(context, picked)?.name ?: "مستند"
            val type = context.contentResolver.getType(picked) ?: ""
            if (type.startsWith("text/") || name.endsWith(".txt", true) || name.endsWith(".md", true) || name.endsWith(".csv", true)) {
                body = runCatching { context.contentResolver.openInputStream(picked)?.bufferedReader()?.use { it.readText() } ?: "" }.getOrDefault("")
                status = "محرر النصوص"
            } else {
                body = ""
                status = "تم اختيار الملف"
            }
        }
    }
    Scaffold(containerColor = Pale, topBar = {
        Row(Modifier.fillMaxWidth().background(Navy).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = Blue, shape = RoundedCornerShape(12.dp), modifier = Modifier.size(42.dp)) {
                Box(contentAlignment = Alignment.Center) { Text("W", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black) }
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text("W*S Office", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text("مكتبك ومستنداتك في مكان واحد", color = Color(0xFFCBD5E1), fontSize = 12.sp)
            }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("مرحبًا بك 👋", color = Navy, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text("افتح ملفاتك أو أنشئ مستندًا نصيًا جديدًا.", color = Color(0xFF64748B))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { open.launch(arrayOf("*/*")) }, modifier = Modifier.weight(1f).height(58.dp)) {
                    Icon(Icons.Default.FolderOpen, null); Spacer(Modifier.width(8.dp)); Text("فتح ملف")
                }
                OutlinedButton(onClick = { uri = null; name = "مستند جديد.txt"; body = ""; status = "مستند نصي جديد" }, modifier = Modifier.weight(1f).height(58.dp)) {
                    Icon(Icons.Default.Description, null); Spacer(Modifier.width(6.dp)); Text("مستند جديد")
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Workspaces, null, tint = Blue)
                        Spacer(Modifier.width(8.dp))
                        Text("مساحة العمل", fontWeight = FontWeight.Bold, color = Navy, modifier = Modifier.weight(1f))
                        Text(status, color = Blue, fontSize = 11.sp)
                    }
                    if (name.isNotBlank()) {
                        Text(name, color = Navy, fontWeight = FontWeight.SemiBold)
                        if (body.isNotEmpty() || name.endsWith(".txt", true) || name.endsWith(".md", true) || name.endsWith(".csv", true)) {
                            OutlinedTextField(value = body, onValueChange = { body = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 220.dp), label = { Text("محتوى المستند") })
                            Button(onClick = {
                                val target = uri
                                if (target != null) runCatching { context.contentResolver.openOutputStream(target, "wt")?.bufferedWriter()?.use { it.write(body) } }
                                else status = "اختر مكان الحفظ من تطبيق الملفات"
                                if (target != null) status = "تم حفظ التغييرات"
                            }, modifier = Modifier.align(Alignment.End)) { Icon(Icons.Default.Save, null); Spacer(Modifier.width(6.dp)); Text("حفظ") }
                        } else {
                            Text("يمكنك فتح هذا الملف باستخدام تطبيق متوافق مثبت على هاتفك.", color = Color(0xFF64748B))
                            Button(onClick = {
                                uri?.let { selected ->
                                    val mime = context.contentResolver.getType(selected) ?: "*/*"
                                    val intent = Intent(Intent.ACTION_VIEW).apply { setDataAndType(selected, mime); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                                    runCatching { context.startActivity(Intent.createChooser(intent, "فتح باستخدام")) }
                                }
                            }) { Text("فتح باستخدام تطبيق آخر") }
                        }
                    } else {
                        Text("لم يتم فتح أي ملف بعد.", color = Color(0xFF64748B))
                    }
                }
            }
            Text("الصيغ الشائعة", color = Navy, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("PDF", "DOCX", "XLSX", "PPTX").forEach { tag ->
                    Surface(color = Color.White, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) {
                        Text(tag, color = Blue, fontWeight = FontWeight.Bold, modifier = Modifier.padding(12.dp))
                    }
                }
            }
            Text("ملاحظة: تحرير Word وExcel وPowerPoint الكامل ومحرك عرض PDF المتقدم يحتاجان إلى دمج محركات متخصصة في إصدار لاحق.", color = Color(0xFF64748B), fontSize = 12.sp)
        }
    }
}
