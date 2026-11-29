package com.embasic.rgbstudio

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.embasic.rgbstudio.animation.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

private class TimelineStorage(context:Context){
    private val prefs=context.getSharedPreferences("timeline_v1",Context.MODE_PRIVATE)
    fun load():Pair<TimelineDraft,TimelineFavorites>{
        val draft=prefs.getString("draft",null)?.let{ErsCodec.decode(it.toByteArray(Charsets.UTF_8))}?:TimelineDraft.empty()
        val raw=prefs.getStringSet("favorites",emptySet())?:emptySet()
        require(raw.size<=8)
        return draft to TimelineFavorites(raw.map{ErsCodec.decode(it.toByteArray(Charsets.UTF_8))}.sortedBy{it.name})
    }
    fun save(draft:TimelineDraft,favorites:TimelineFavorites){
        check(prefs.edit().putString("draft",ErsCodec.encode(draft)).putStringSet("favorites",favorites.items.map{ErsCodec.encode(it)}.toSet()).commit())
    }
}
private fun readErs(context:Context,uri:Uri):TimelineDraft{
    val data=context.contentResolver.openInputStream(uri)?.use{input->
        val out=ByteArrayOutputStream();val buf=ByteArray(2048)
        while(true){val n=input.read(buf);if(n<0)break;require(n>0 && out.size()+n<=ErsCodec.MAX_BYTES);out.write(buf,0,n)}
        out.toByteArray()
    }?:error("No input")
    return ErsCodec.decode(data)
}
@Composable internal fun TimelinePanel(l:StudioLanguage){
    val context=LocalContext.current.applicationContext
    val storage=remember(context){TimelineStorage(context)}
    val scope=rememberCoroutineScope()
    var history by remember{mutableStateOf(TimelineHistory())}
    var favorites by remember{mutableStateOf(TimelineFavorites())}
    var selected by remember{mutableIntStateOf(0)}
    var status by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(true)}
    var storageValid by remember{mutableStateOf(false)}
    var pendingExport by remember{mutableStateOf<TimelineDraft?>(null)}
    fun edit(f:()->TimelineDraft){
        try{history=history.edit(f());selected=selected.coerceIn(history.draft.tiles.indices);status=""}
        catch(e:Exception){status=l.text("Geçersiz değer veya sınır aşıldı.","Invalid value or limit exceeded.")}
    }
    fun save(nextFavorites:TimelineFavorites){
        if(busy||!storageValid)return
        val snapshot=history.draft;busy=true
        scope.launch{
            try{withContext(Dispatchers.IO){storage.save(snapshot,nextFavorites)};favorites=nextFavorites;status=l.text("Yerel kayıt tamamlandı.","Local save completed.")}
            catch(e:CancellationException){throw e}catch(e:Exception){status=l.text("Yerel kayıt başarısız.","Local save failed.")}
            finally{busy=false}
        }
    }
    LaunchedEffect(storage){
        try{val loaded=withContext(Dispatchers.IO){storage.load()};history=TimelineHistory(loaded.first);favorites=loaded.second;storageValid=true}
        catch(e:CancellationException){throw e}catch(e:Exception){status=l.text("Yerel veri geçersiz; üzerine yazma kilitli.","Invalid local data; overwrite locked.")}
        finally{busy=false}
    }
    val importFile=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null&&!busy){busy=true;scope.launch{
            try{val d=withContext(Dispatchers.IO){readErs(context,uri)};history=history.edit(d);selected=0;status=l.text("Dosya doğrulandı; taslak değişti.","File validated; draft changed.")}
            catch(e:CancellationException){throw e}catch(e:Exception){status=l.text("Dosya reddedildi; taslak korundu.","File rejected; draft preserved.")}
            finally{busy=false}
        }}
    }
    val exportFile=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->
        val snapshot=pendingExport;pendingExport=null
        if(uri!=null&&snapshot!=null&&!busy){busy=true;scope.launch{
            try{withContext(Dispatchers.IO){context.contentResolver.openOutputStream(uri,"wt")?.use{it.write(ErsCodec.encode(snapshot).toByteArray(Charsets.UTF_8))}?:error("No output")};status=l.text("Dışa aktarma tamamlandı.","Export completed.")}
            catch(e:CancellationException){throw e}catch(e:Exception){status=l.text("Dışa aktarma başarısız; dosyayı kontrol edin.","Export failed; check the file.")}
            finally{busy=false}
        }}
    }
    val draft=history.draft
    val tile=draft.tiles[selected.coerceIn(draft.tiles.indices)]
    Text(l.text("Animation Studio — statik zaman çizelgesi","Animation Studio — static timeline"),modifier=Modifier.semantics{heading()},style=MaterialTheme.typography.titleLarge)
    Text(l.text("Oynatma yok. Süreler yalnızca tasarım verisidir. Değişiklikleri kaydetmeden sekmeden ayrılmayın.","No playback. Durations are design data only. Save changes before leaving this tab."))
    if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
    if(status.isNotEmpty())Text(status,style=MaterialTheme.typography.bodyMedium)
    var name by remember(draft.name){mutableStateOf(draft.name)}
    OutlinedTextField(value=name,onValueChange={if(it.length<=40)name=it},label={Text(l.text("Taslak adı","Draft name"))},singleLine=true,enabled=!busy)
    OutlinedButton(onClick={edit{draft.rename(name)}},enabled=!busy){Text(l.text("Adı uygula","Apply name"))}
    Text("${draft.tiles.size}/64 · ${draft.totalMs}/60000 ms")
    draft.tiles.forEachIndexed{i,t->
        val chosen=i==selected
        OutlinedButton(onClick={selected=i},enabled=!busy,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Text("${i+1}${if(chosen)" ✓" else ""}")
                listOf(t.rings.first,t.rings.second).forEach{r->val c=r.output();Box(Modifier.size(20.dp).background(Color(c.red,c.green,c.blue)))}
                Text("${t.durationMs} ms · ${t.rings.first.brightness}% / ${t.rings.second.brightness}%")
            }
        }
    }
    Text(l.text("Seçili adım","Selected step")+" ${selected+1}",style=MaterialTheme.typography.titleMedium)
    RingPreview(tile.rings,l)
    listOf(RingSide.FIRST,RingSide.SECOND).forEach{side->
        val r=if(side==RingSide.FIRST)tile.rings.first else tile.rings.second
        var hex by remember(selected,r){mutableStateOf(ColorMath.hex(r.color))}
        var brightness by remember(selected,r){mutableStateOf(r.brightness.toString())}
        val caption=if(side==RingSide.FIRST)"LED 1" else "LED 2"
        OutlinedTextField(value=hex,onValueChange={if(it.length<=7)hex=it},label={Text("$caption HEX")},singleLine=true,enabled=!busy)
        OutlinedTextField(value=brightness,onValueChange={if(it.length<=2)brightness=it},label={Text("$caption % (0–20)")},singleLine=true,enabled=!busy)
        OutlinedButton(enabled=!busy,onClick={edit{val ring=Ring(ColorMath.parseHex(hex),brightness.toInt());draft.replace(selected,tile.copy(rings=if(side==RingSide.FIRST)tile.rings.copy(first=ring)else tile.rings.copy(second=ring)))}}){Text(l.text("Halkayı uygula","Apply ring"))}
    }
    var duration by remember(selected,tile.durationMs){mutableStateOf(tile.durationMs.toString())}
    OutlinedTextField(value=duration,onValueChange={if(it.length<=5)duration=it},label={Text(l.text("Süre ms (500–10000)","Duration ms (500–10000)"))},singleLine=true,enabled=!busy)
    OutlinedButton(enabled=!busy,onClick={edit{draft.replace(selected,tile.copy(durationMs=duration.toInt()))}}){Text(l.text("Süreyi uygula","Apply duration"))}
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
        OutlinedButton(enabled=!busy,onClick={edit{draft.add(TimelineTile(DualRings.OFF,1000))}}){Text(l.text("Ekle","Add"))}
        OutlinedButton(enabled=!busy,onClick={edit{draft.duplicate(selected)}}){Text(l.text("Çoğalt","Duplicate"))}
    }
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
        OutlinedButton(enabled=!busy&&selected>0,onClick={val i=selected;edit{draft.move(i,i-1)};selected=i-1}){Text(l.text("Yukarı","Up"))}
        OutlinedButton(enabled=!busy&&selected<draft.tiles.lastIndex,onClick={val i=selected;edit{draft.move(i,i+1)};selected=i+1}){Text(l.text("Aşağı","Down"))}
        OutlinedButton(enabled=!busy&&draft.tiles.size>1,onClick={edit{draft.remove(selected)}}){Text(l.text("Sil","Delete"))}
    }
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
        OutlinedButton(enabled=!busy&&history.canUndo,onClick={history=history.undo();selected=selected.coerceIn(history.draft.tiles.indices)}){Text(l.text("Geri al","Undo"))}
        OutlinedButton(enabled=!busy&&history.canRedo,onClick={history=history.redo();selected=selected.coerceIn(history.draft.tiles.indices)}){Text(l.text("Yinele","Redo"))}
    }
    Button(enabled=!busy&&storageValid,onClick={save(favorites)}){Text(l.text("Taslağı yerelde kaydet","Save local draft"))}
    OutlinedButton(enabled=!busy&&storageValid,onClick={try{save(favorites.save(draft))}catch(e:Exception){status=l.text("Favori sınırı aşıldı.","Favorite limit exceeded.")}}){Text(l.text("Favoriye kaydet / aynı adı güncelle","Save favorite / replace same name"))}
    Text(l.text("Favoriler","Favorites")+" ${favorites.items.size}/8")
    favorites.items.forEach{f->
        Text(f.name)
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            OutlinedButton(enabled=!busy,onClick={edit{f};selected=0}){Text(l.text("Aç","Open"))}
            OutlinedButton(enabled=!busy&&storageValid,onClick={save(favorites.remove(f.name))}){Text(l.text("Favoriden çıkar","Remove favorite"))}
        }
    }
    OutlinedButton(enabled=!busy,onClick={importFile.launch(arrayOf("application/json","text/plain","application/octet-stream"))}){Text(l.text(".ers içe aktar","Import .ers"))}
    OutlinedButton(enabled=!busy&&pendingExport==null,onClick={pendingExport=draft;try{exportFile.launch("${draft.name}.ers")}catch(e:Exception){pendingExport=null;status=l.text("Dosya seçici açılamadı.","File picker unavailable.")}}){Text(l.text(".ers dışa aktar","Export .ers"))}
    Text(l.text("Fiziksel çıktı ve otomatik oynatma yok.","No physical output or autoplay."))
}
