package com.bhupendra.hamroloksewa.ui

import android.content.Intent
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebViewRenderProcess
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.text.HtmlCompat
import com.bhupendra.hamroloksewa.data.*
import kotlinx.coroutines.launch

private enum class Tab(val label: String) { HOME("Home"), SUBJECTS("Subjects"), BOOKMARKS("Bookmarks"), SETTINGS("Settings") }
@Composable fun AppRoot(repo: ContentRepository, prefs: PreferencesStore) {
    var tab by rememberSaveable { mutableStateOf(Tab.HOME.name) }
    var route by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val notes by repo.notes.collectAsState(initial=emptyList())
    val bookmarks by repo.bookmarks.collectAsState(initial=emptyList())
    val font by prefs.fontSize.collectAsState(initial=16)
    var search by rememberSaveable { mutableStateOf("") }
    Scaffold(
        bottomBar = { if(route.isBlank()) NavigationBar { Tab.values().forEach { t ->
            NavigationBarItem(selected=tab==t.name, onClick={tab=t.name}, icon={ Icon(when(t){Tab.HOME->Icons.Default.Home;Tab.SUBJECTS->Icons.Default.Category;Tab.BOOKMARKS->Icons.Default.Bookmark;Tab.SETTINGS->Icons.Default.Settings},null) }, label={Text(t.label)})
        } } }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                route=="note" -> NoteReader(repo, selected, font, prefs, onBack={route=""})
                route=="quiz" -> QuizScreen(repo, onBack={route=""})
                route=="affairs" -> AffairsScreen(repo, onBack={route=""})
                route=="riddles" -> RiddlesScreen(repo, onBack={route=""})
                route=="search" -> SearchScreen(repo, onOpen={selected=it;route="note"}, onBack={route=""})
                route=="category" -> CategoryScreen(repo, selected, onOpen={selected=it;route="note"}, onBack={route=""})
                else -> when(Tab.valueOf(tab)) {
                    Tab.HOME -> HomeScreen(notes, onOpen={selected=it;route="note"}, onRoute={route=it}, onSearch={route="search"}, onSync={scope.launch { repo.sync() }})
                    Tab.SUBJECTS -> SubjectsScreen(notes, onSelect={selected=it;route="category"})
                    Tab.BOOKMARKS -> BookmarksScreen(repo, onOpen={selected=it;route="note"})
                    Tab.SETTINGS -> SettingsScreen(prefs, onSync={scope.launch { repo.sync() }})
                }
            }
        }
    }
}
@Composable private fun Page(title:String, onBack:(()->Unit)?=null, content:@Composable ColumnScope.()->Unit) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()).padding(16.dp)) {
        if(onBack!=null) Row(verticalAlignment=Alignment.CenterVertically) { IconButton(onClick=onBack){Icon(Icons.Default.ArrowBack,null)}; Text(title, style=MaterialTheme.typography.titleLarge, fontWeight=FontWeight.Bold) }
        else Text(title, style=MaterialTheme.typography.headlineMedium, fontWeight=FontWeight.Bold)
        Spacer(Modifier.height(12.dp)); content()
    }
}
@Composable private fun SurfaceCard(modifier:Modifier=Modifier, content:@Composable ColumnScope.()->Unit) {
    Card(modifier, shape=RoundedCornerShape(16.dp), colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface), border=BorderStroke(1.dp,MaterialTheme.colorScheme.outlineVariant)) { Column(Modifier.padding(16.dp),content=content) }
}
@Composable private fun HomeScreen(notes:List<NoteEntity>, onOpen:(String)->Unit, onRoute:(String)->Unit, onSearch:()->Unit, onSync:()->Unit) {
    var syncing by remember { mutableStateOf(false) }
    Page("नमस्कार! 👋") {
        Row(verticalAlignment=Alignment.CenterVertically) { Text("Hamro Loksewa", style=MaterialTheme.typography.titleLarge, fontWeight=FontWeight.Bold, modifier=Modifier.weight(1f)); IconButton(onClick=onSearch){Icon(Icons.Default.Search,null)}; IconButton(onClick={ syncing=true; onSync(); syncing=false }) { if(syncing) CircularProgressIndicator(Modifier.size(20.dp)) else Icon(Icons.Default.Sync,null) } }
        SurfaceCard(Modifier.fillMaxWidth()) { Text("तयारी आजैदेखि सुरु गरौँ", color=MaterialTheme.colorScheme.primary, style=MaterialTheme.typography.titleLarge, fontWeight=FontWeight.Bold); Text("Learn Today, Lead Tomorrow"); Text("लोकसेवा तयारीका नोट्स, अभ्यास र समसामयिक सामग्री एउटै ठाउँमा।") }
        Text("Quick Access", style=MaterialTheme.typography.titleLarge, fontWeight=FontWeight.Bold)
        val actions=listOf("Subjects" to "category","MCQ Practice" to "quiz","Current Affairs" to "affairs","Riddles / Trivia" to "riddles","Newspaper Digest" to "affairs","Past Papers" to "category","Subjective Notes" to "category","Objective Notes" to "category")
        actions.chunked(2).forEach { pair -> Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) { pair.forEach { (label,dest)-> SurfaceCard(Modifier.weight(1f).clickable { onRoute(dest) }) { Text(label,fontWeight=FontWeight.SemiBold); Text("Explore →",color=MaterialTheme.colorScheme.primary) } }; if(pair.size==1) Spacer(Modifier.weight(1f)) }; Spacer(Modifier.height(8.dp)) }
        Text("Featured Notes", style=MaterialTheme.typography.titleLarge, fontWeight=FontWeight.Bold)
        notes.take(6).forEach { NoteRow(it){onOpen(it.id)} }
    }
}
@Composable private fun NoteRow(note:NoteEntity,onClick:()->Unit) { SurfaceCard(Modifier.fillMaxWidth().clickable(onClick=onClick)) { Text(note.category.uppercase(),color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.labelSmall); Text(note.title,fontWeight=FontWeight.Bold); Text(note.summary,maxLines=2) } }
@Composable private fun SubjectsScreen(notes:List<NoteEntity>,onSelect:(String)->Unit) {
    val subjects=notes.map{it.category}.distinct()
    Page("Subjects") { subjects.forEach { subject -> SurfaceCard(Modifier.fillMaxWidth().clickable{onSelect(subject)}) { Text("📚  $subject",fontWeight=FontWeight.Bold); Text("${notes.count{it.category==subject}} notes") } } }
}
@Composable private fun CategoryScreen(repo:ContentRepository, category:String,onOpen:(String)->Unit,onBack:()->Unit) {
    val items by repo.category(category).collectAsState(initial=emptyList()); var q by rememberSaveable{mutableStateOf("")}
    Page(category,onBack) { OutlinedTextField(q,{q=it},Modifier.fillMaxWidth(),placeholder={Text("Search notes")},trailingIcon={if(q.isNotEmpty()) IconButton(onClick={q=""}){Icon(Icons.Default.Close,null)}})
        items.filter{it.title.contains(q,true)||it.summary.contains(q,true)}.forEach{NoteRow(it){onOpen(it.id)}}
    }
}
@Composable private fun NoteReader(repo:ContentRepository,id:String,font:Int,prefs:PreferencesStore,onBack:()->Unit) {
    var note by remember { mutableStateOf<NoteEntity?>(null) }; var saved by remember { mutableStateOf(false) }; var web by rememberSaveable { mutableStateOf(false) }
    var scrollY by rememberSaveable(id){mutableIntStateOf(0)}
    val context= LocalContext.current
    LaunchedEffect(id){ note=repo.note(id); note?.let{repo.openNote(it)} }
    LaunchedEffect(id){ repo.saved(id).collect{saved=it} }
    Page(note?.title ?: "Loading…",onBack) {
        note?.let { n ->
            Text(n.category,color=MaterialTheme.colorScheme.primary); Text("Updated ${java.text.DateFormat.getDateInstance().format(java.util.Date(n.updatedAt))}",style=MaterialTheme.typography.labelSmall)
            Row { Text("Reader mode",Modifier.weight(1f)); TextButton(onClick={web=!web}){Text(if(web)"Native" else "Web layout")} }
            if(web) {
                AndroidView(factory={ctx->WebView(ctx).apply{settings.javaScriptEnabled=false;webViewClient=object:WebViewClient(){override fun onRenderProcessGone(view:WebView?,detail:RenderProcessGoneDetail?):Boolean{web=false;return true}};loadDataWithBaseURL(null,"<meta name='viewport' content='width=device-width, initial-scale=1'><style>body{font:16px sans-serif;line-height:1.7;padding:12px;background:${if(MaterialTheme.colorScheme.background==Color(0xFF121212)) "#121212" else "#fff"};color:${if(MaterialTheme.colorScheme.background==Color(0xFF121212)) "#fff" else "#222"}}</style>${n.html}","text/html","UTF-8",null)}},update={})
            } else {
                AndroidView(factory={ctx->android.widget.TextView(ctx).apply{ textSize=font.toFloat(); setTextColor(android.graphics.Color.DKGRAY); setPadding(12,12,12,12); isVerticalScrollBarEnabled=true; overScrollMode=android.view.View.OVER_SCROLL_NEVER; setOnTouchListener { v,_ -> scrollY=v.scrollY; false }; requestRectangleOnScreen(null,false) }}, update={v->v.text=HtmlCompat.fromHtml(n.html,HtmlCompat.FROM_HTML_MODE_COMPACT);v.textSize=font.toFloat(); if(v.scrollY==0 && scrollY>0) v.post{v.scrollTo(0,scrollY)} })
            }
            Row(verticalAlignment=Alignment.CenterVertically) { IconButton(onClick={ kotlinx.coroutines.runBlocking { repo.toggleBookmark(n.id,n.title,saved) } }){Icon(if(saved)Icons.Default.Bookmark else Icons.Default.BookmarkBorder,null)}; TextButton(onClick={val i=Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,n.title+"\n"+n.summary);context.startActivity(Intent.createChooser(i,"Share note"))}){Text("Share")} }
            Row(verticalAlignment=Alignment.CenterVertically){TextButton(onClick={scrollY=0;}){Text("A-")};Text("$font sp");TextButton(onClick={}){Text("A+")}}
        }
    }
}
@Composable private fun QuizScreen(repo:ContentRepository,onBack:()->Unit) {
    val questions=listOf("नेपालको संविधान कहिले जारी भयो?" to listOf("२०७२ असोज ३","२०७२ वैशाख १","२०६३ माघ १","२०४७ कात्तिक २३"),"नेपालमा कति प्रदेश छन्?" to listOf("५","६","७","८"))
    val answers=listOf(0,2); var index by rememberSaveable{mutableIntStateOf(0)}; var score by rememberSaveable{mutableIntStateOf(0)}; var selected by rememberSaveable{mutableIntStateOf(-1)}; var done by rememberSaveable{mutableStateOf(false)}
    Page("MCQ Practice",onBack) {
        if(done){Text("Quiz completed",style=MaterialTheme.typography.headlineSmall);Text("Your score: $score / ${questions.size}");questions.forEachIndexed{i,q->Text("${i+1}. ${q.first}");Text("Correct answer: ${q.second[answers[i]]}",color=MaterialTheme.colorScheme.primary)}}
        else {LinearProgressIndicator(progress={(index+1f)/questions.size},Modifier.fillMaxWidth());Text("Question ${index+1} of ${questions.size}");Crossfade(index){i->Text(questions[i].first,style=MaterialTheme.typography.titleLarge)}
            questions[index].second.forEachIndexed{i,opt->SurfaceCard(Modifier.fillMaxWidth().clickable{selected=i}){Text(if(selected==i)"●  $opt" else "○  $opt")}}
            Button(onClick={if(selected>=0){if(selected==answers[index])score++;if(index==questions.lastIndex)done=true else index++;selected=-1}},enabled=selected>=0){Text(if(index==questions.lastIndex)"Finish" else "Next")}
        }
    }
}
@Composable private fun AffairsScreen(repo:ContentRepository,onBack:()->Unit) { val items by repo.affairs.collectAsState(initial=emptyList()); Page("Current Affairs",onBack){items.forEach{SurfaceCard(Modifier.fillMaxWidth()){Text(it.title,fontWeight=FontWeight.Bold);Text(it.body)}}} }
@Composable private fun RiddlesScreen(repo:ContentRepository,onBack:()->Unit) { val items by repo.riddles.collectAsState(initial=emptyList()); var revealed by rememberSaveable{mutableStateOf("")}; Page("Riddles & Trivia",onBack){items.forEach{r->SurfaceCard(Modifier.fillMaxWidth().clickable{revealed=if(revealed==r.id)"" else r.id}){Text(r.question,fontWeight=FontWeight.Bold);if(revealed==r.id){Text("Answer: ${r.answer}",color=MaterialTheme.colorScheme.primary);Text(r.explanation)}else Text("Tap to reveal answer")}}} }
@Composable private fun SearchScreen(repo:ContentRepository,onOpen:(String)->Unit,onBack:()->Unit) { var q by rememberSaveable{mutableStateOf("")}; val results by repo.search(q).collectAsState(initial=emptyList()); Page("Search",onBack){OutlinedTextField(q,{q=it},Modifier.fillMaxWidth(),placeholder={Text("Search notes, subjects and keywords")});results.forEach{NoteRow(it){onOpen(it.id)}}} }
@Composable private fun BookmarksScreen(repo:ContentRepository,onOpen:(String)->Unit) { val marks by repo.bookmarks.collectAsState(initial=emptyList()); val notes by repo.notes.collectAsState(initial=emptyList()); Page("Bookmarks"){marks.forEach{b->notes.find{it.id==b.contentId}?.let{NoteRow(it){onOpen(it.id)}}}} }
@Composable private fun SettingsScreen(prefs:PreferencesStore,onSync:()->Unit) {
    val scope= rememberCoroutineScope(); val theme by prefs.theme.collectAsState(initial=ThemeMode.SYSTEM); val font by prefs.fontSize.collectAsState(initial=16)
    Page("Settings") {
        Text("Appearance",style=MaterialTheme.typography.titleMedium)
        SingleChoiceSegmentedButtonRow { ThemeMode.values().forEachIndexed{i,m->SegmentedButton(selected=theme==m,onClick={scope.launch{prefs.setTheme(m)}},shape=SegmentedButtonDefaults.itemShape(i,ThemeMode.values().size)){Text(m.name.lowercase().replaceFirstChar{it.uppercase()})}} }
        Text("Default font size: ${font}sp");Slider(value=font.toFloat(),onValueChange={scope.launch{prefs.setFont(it.toInt())}},valueRange=12f..32f,steps=19)
        Button(onClick=onSync,modifier=Modifier.fillMaxWidth()){Icon(Icons.Default.Sync,null);Spacer(Modifier.width(8.dp));Text("Sync Now")}
        Text("Publisher: Hamro Loksewa");Text("Version: 1.0.0");Text("© 2026 Hamro Loksewa")
    }
}
