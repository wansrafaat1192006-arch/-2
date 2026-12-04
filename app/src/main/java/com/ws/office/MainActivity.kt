package com.ws.office

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.widget.ImageView
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.documentfile.provider.DocumentFile
import java.io.InputStreamReader

private val BG=Color(0xFF101116)
private val CARD=Color(0xFF1B1D26)
private val PURPLE=Color(0xFF927BFF)
private val MUTED=Color(0xFF9A9EAD)
private val WHITE=Color(0xFFF7F7FB)
private data class Doc(val uri:Uri,val name:String,val kind:String,val pages:Int=0)

class MainActivity:ComponentActivity(){
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState)
  window.statusBarColor=android.graphics.Color.rgb(16,17,22)
  window.navigationBarColor=android.graphics.Color.rgb(16,17,22)
  setContent { MaterialTheme(colorScheme=darkColorScheme(primary=PURPLE,background=BG,surface=CARD)){ OfficeApp() } }
 }
}

@Composable private fun OfficeApp(){
 val ctx=androidx.compose.ui.platform.LocalContext.current
 var tab by remember { mutableIntStateOf(0) }
 var doc by remember { mutableStateOf<Doc?>(null) }
 var text by remember { mutableStateOf("") }
 var page by remember { mutableIntStateOf(0) }
 var count by remember { mutableIntStateOf(0) }
 var bitmap by remember { mutableStateOf<Bitmap?>(null) }
 var message by remember { mutableStateOf("") }
 var search by remember { mutableStateOf("") }
 var filter by remember { mutableStateOf("الكل") }
 val recent= remember { mutableStateListOf<Doc>() }
 val fav= remember { mutableStateListOf<String>() }

 fun open(uri:Uri){
  message=""
  val name=runCatching{
   ctx.contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use{c->if(c.moveToFirst())c.getString(0) else null}
  }.getOrNull()?:DocumentFile.fromSingleUri(ctx,uri)?.name?:"مستند"
  val mime=ctx.contentResolver.getType(uri).orEmpty().lowercase()
  val n=name.trim().lowercase()
  val pdf=n.endsWith(".pdf")||mime.contains("pdf")||runCatching{
   ctx.contentResolver.openInputStream(uri)?.use{input->val h=ByteArray(5);input.read(h)==5&&String(h,Charsets.US_ASCII)=="%PDF-"}?:false
  }.getOrDefault(false)
  val txt=listOf(".txt",".md",".csv",".json",".xml",".log").any{n.endsWith(it)}||mime.startsWith("text/")||mime.contains("json")||mime.contains("xml")
  runCatching{ctx.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)}
  if(pdf){
   val info=pdfInfo(ctx,uri);count=info.first;page=0;bitmap=info.second
   doc=Doc(uri,name,"PDF",count)
   if(count==0)message="تعذّر قراءة PDF. قد يكون الملف تالفًا أو محميًا."
  }else if(txt){
   doc=Doc(uri,name,"نص")
   text=runCatching{ctx.contentResolver.openInputStream(uri)?.use{InputStreamReader(it).readText()}?:""}.getOrElse{message="تعذّرت قراءة الملف";""}
  }else doc=Doc(uri,name,kind(n,mime))
  doc?.let{d->recent.removeAll{it.uri==d.uri};recent.add(0,d)}
 }
 val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){u->if(u!=null)open(u)}
 val creator=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")){u->if(u!=null)runCatching{ctx.contentResolver.openOutputStream(u)?.bufferedWriter()?.use{it.write(text)};open(u)}}
 Scaffold(containerColor=BG,bottomBar={
  NavigationBar(containerColor=CARD){
   NavigationBarItem(selected=tab==0,onClick={tab=0;doc=null},icon={Icon(Icons.Default.Home,null)},label={Text("الرئيسية")})
   NavigationBarItem(selected=tab==1,onClick={tab=1;doc=null},icon={Icon(Icons.Default.Folder,null)},label={Text("مستنداتي")})
   NavigationBarItem(selected=tab==2,onClick={tab=2;doc=null},icon={Icon(Icons.Default.Star,null)},label={Text("المفضلة")})
  }
 }){pad->
  if(doc!=null){
   Column(Modifier.fillMaxSize().padding(pad).background(BG)){
    Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically){
     IconButton({doc=null}){Icon(Icons.Default.ArrowForward,"رجوع",tint=WHITE)}
     Column(Modifier.weight(1f)){Text(doc!!.name,color=WHITE,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis);Text(if(doc!!.kind=="PDF")"الصفحة \${page+1} من $count" else doc!!.kind,color=MUTED,fontSize=12.sp)}
     IconButton({if(fav.contains(doc!!.name))fav.remove(doc!!.name)else fav.add(doc!!.name)}){Icon(if(fav.contains(doc!!.name))Icons.Default.Star else Icons.Default.StarBorder,null,tint=PURPLE)}
    }
    when(doc!!.kind){
     "PDF"->{
      if(message.isNotBlank())Text(message,color=Color(0xFFFF8A80),modifier=Modifier.padding(12.dp))
      Box(Modifier.weight(1f).fillMaxWidth().padding(12.dp),contentAlignment=Alignment.Center){
       if(bitmap!=null)AndroidView(factory={ImageView(it).apply{adjustViewBounds=true;scaleType=ImageView.ScaleType.FIT_CENTER}},update={it.setImageBitmap(bitmap)},modifier=Modifier.fillMaxSize())
       else Text("لا توجد صفحة للعرض",color=MUTED)
      }
      Row(Modifier.fillMaxWidth().padding(12.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
       FilledTonalButton(onClick={page=(page-1).coerceAtLeast(0);bitmap=render(ctx,doc!!.uri,page)},enabled=page>0){Text("السابق")}
       Text("\${page+1} / \${count.coerceAtLeast(1)}",color=WHITE)
       FilledTonalButton(onClick={page=(page+1).coerceAtMost(count-1);bitmap=render(ctx,doc!!.uri,page)},enabled=page+1<count){Text("التالي")}
      }
      Column(Modifier.fillMaxWidth().background(CARD,RoundedCornerShape(topStart=24.dp,topEnd=24.dp)).padding(18.dp)){
       Row(verticalAlignment=Alignment.CenterVertically){Icon(Icons.Default.AutoAwesome,null,tint=PURPLE);Spacer(Modifier.width(8.dp));Text("أدوات المستند",color=WHITE,fontWeight=FontWeight.Bold)}
       Text("التلخيص والترجمة واستخراج الأرقام تحتاج ربط خدمة مساعد ذكي في إصدار لاحق.",color=MUTED,fontSize=12.sp)
      }
     }
     "نص"->{
      OutlinedTextField(text,{text=it},Modifier.weight(1f).fillMaxWidth().padding(14.dp),label={Text("محتوى المستند")})
      Button(onClick={runCatching{ctx.contentResolver.openOutputStream(doc!!.uri,"wt")?.bufferedWriter()?.use{it.write(text)};message="تم الحفظ"}.onFailure{message="فشل الحفظ"}},modifier=Modifier.align(Alignment.End).padding(14.dp)){Icon(Icons.Default.Save,null);Text("حفظ")}
      if(message.isNotBlank())Text(message,color=PURPLE)
     }
     else->Box(Modifier.weight(1f).fillMaxWidth().padding(24.dp),contentAlignment=Alignment.Center){Text("فتح ومعاينة \${doc!!.kind} داخليًا يحتاج محرك Office متخصصًا. يمكنك اختيار تطبيق متوافق من جهازك.",color=MUTED)}
    }
   }
  }else if(tab==0){
   LazyColumn(Modifier.fillMaxSize().padding(pad).padding(horizontal=20.dp),contentPadding=PaddingValues(vertical=24.dp),verticalArrangement=Arrangement.spacedBy(18.dp)){
    item{Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text("مساء الخير",color=MUTED);Text("ملفاتي",color=WHITE,fontSize=30.sp,fontWeight=FontWeight.ExtraBold)};IconButton({picker.launch(arrayOf("*/*"))}){Icon(Icons.Default.Search,null,tint=WHITE)}}}
    item{Column(Modifier.fillMaxWidth().background(PURPLE,RoundedCornerShape(26.dp)).padding(22.dp),horizontalAlignment=Alignment.End){
     Text("افتح أي مستند\\nبلمسة واحدة",color=BG,fontSize=25.sp,fontWeight=FontWeight.ExtraBold)
     Text("PDF وWord وExcel وPowerPoint والمزيد",color=BG,fontSize=13.sp)
     Button(onClick={picker.launch(arrayOf("*/*"))},modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=BG)){Icon(Icons.Default.FolderOpen,null);Text("اختر ملفًا من جهازك",color=WHITE)}
    }}
    item{Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf("Excel","Word","PDF").forEach{label->Box(Modifier.weight(1f).height(58.dp).background(CARD,RoundedCornerShape(16.dp)),contentAlignment=Alignment.Center){Text(label,color=WHITE,fontWeight=FontWeight.Bold)}}}}
    item{Row(verticalAlignment=Alignment.CenterVertically){Text("فُتح مؤخرًا",color=WHITE,fontSize=20.sp,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f));TextButton({picker.launch(arrayOf("*/*"))}){Text("فتح ملف")}}}
    if(recent.isEmpty())item{Empty("لا توجد مستندات حديثة","ابدأ باختيار ملف من جهازك")}
    items(recent.take(10),key={it.uri.toString()}){d->DocRow(d){open(d.uri)}}
    item{OutlinedButton(onClick={text="";creator.launch("مستند جديد.txt")},modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.NoteAdd,null);Text("إنشاء مستند نصي")}}
   }
  }else{
   val list=(if(tab==1)recent else recent.filter{fav.contains(it.name)}).filter{it.name.contains(search,true)&&(filter=="الكل"||it.kind==filter)}
   LazyColumn(Modifier.fillMaxSize().padding(pad).padding(horizontal=20.dp),contentPadding=PaddingValues(vertical=22.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
    item{Text(if(tab==1)"مستنداتي" else "المفضلة",color=WHITE,fontSize=29.sp,fontWeight=FontWeight.ExtraBold)}
    item{OutlinedTextField(search,{search=it},Modifier.fillMaxWidth(),placeholder={Text("ابحث باسم المستند...")},leadingIcon={Icon(Icons.Default.Search,null)},singleLine=true)}
    item{Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("الكل","PDF","Word","Excel","PowerPoint","نص").forEach{f->FilterChip(filter==f,{filter=f},{Text(f)})}}}
    if(list.isEmpty())item{Empty("لا توجد ملفات هنا","اختر ملفًا من جهازك ليظهر هنا")}
    items(list,key={it.uri.toString()}){d->DocRow(d){open(d.uri)}}
    item{Button(onClick={picker.launch(arrayOf("*/*"))},modifier=Modifier.fillMaxWidth()){Text("اختيار ملف")}}
   }
  }
 }
}

@Composable private fun DocRow(d:Doc,onClick:()->Unit){
 Row(Modifier.fillMaxWidth().background(CARD,RoundedCornerShape(18.dp)).clickable(onClick=onClick).padding(14.dp),verticalAlignment=Alignment.CenterVertically){
  Surface(color=PURPLE,shape=RoundedCornerShape(12.dp),modifier=Modifier.size(46.dp)){Box(contentAlignment=Alignment.Center){Icon(Icons.Default.Description,null,tint=BG)}}
  Spacer(Modifier.width(12.dp));Column(Modifier.weight(1f)){Text(d.name,color=WHITE,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis);Text(d.kind+(if(d.pages>0)" · \${d.pages} صفحة" else ""),color=MUTED,fontSize=12.sp)}
  Icon(Icons.Default.ChevronLeft,null,tint=MUTED)
 }
}
@Composable private fun Empty(title:String,sub:String){
 Column(Modifier.fillMaxWidth().background(CARD,RoundedCornerShape(20.dp)).padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally){Icon(Icons.Default.FolderOpen,null,tint=PURPLE);Text(title,color=WHITE,fontWeight=FontWeight.Bold);Text(sub,color=MUTED,fontSize=12.sp)}
}
private fun kind(n:String,m:String)=when{n.endsWith(".doc")||n.endsWith(".docx")||m.contains("word")->"Word";n.endsWith(".xls")||n.endsWith(".xlsx")||m.contains("sheet")->"Excel";n.endsWith(".ppt")||n.endsWith(".pptx")||m.contains("presentation")->"PowerPoint";else->"ملف"}
private fun pdfInfo(ctx:android.content.Context,u:Uri):Pair<Int,Bitmap?> = runCatching{
 val fd=ctx.contentResolver.openFileDescriptor(u,"r")?:return 0 to null
 fd.use{p->PdfRenderer(p).use{r->if(r.pageCount==0)return 0 to null;r.pageCount to draw(r,0)}}
}.getOrElse{0 to null}
private fun render(ctx:android.content.Context,u:Uri,index:Int):Bitmap?=runCatching{
 val fd=ctx.contentResolver.openFileDescriptor(u,"r")?:return null
 fd.use{p->PdfRenderer(p).use{r->if(index !in 0 until r.pageCount)return null;draw(r,index)}}
}.getOrNull()
private fun draw(r:PdfRenderer,index:Int):Bitmap=r.openPage(index).use{p->
 val w=1200;val h=(w.toFloat()*p.height/p.width).toInt().coerceAtLeast(1)
 Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888).also{b->b.eraseColor(android.graphics.Color.WHITE);p.render(b,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)}
}
