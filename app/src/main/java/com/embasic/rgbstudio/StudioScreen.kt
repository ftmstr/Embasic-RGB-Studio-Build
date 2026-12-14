package com.embasic.rgbstudio

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.embasic.rgbstudio.animation.*
import com.embasic.rgbstudio.hardware.*

private fun Rgb.uiColor()=Color(red,green,blue)
private fun StudioLanguage.page(p:StudioPage)=when(p){StudioPage.HOME->text("Ana sayfa","Home");StudioPage.EFFECTS->text("Efektler","Effects");StudioPage.STUDIO->"Studio";StudioPage.AUTOMATION->text("Otomasyon","Automation");StudioPage.SETTINGS->text("Ayarlar","Settings")}
private fun StudioLanguage.category(c:EffectCategory)=when(c){EffectCategory.SIGNAL->text("Sinyal","Signal");EffectCategory.RGB->"RGB";EffectCategory.NATURE->text("Doğa","Nature");EffectCategory.ENTERTAINMENT->text("Eğlence","Entertainment")}
private fun StudioLanguage.kind(k:EffectKind)=when(k){EffectKind.STATIC_PALETTE->text("Statik","Static");EffectKind.SYMBOLIC_ONLY->text("Sembolik","Symbolic");EffectKind.DEFERRED->text("Ertelendi","Deferred")}
private fun StudioTheme.scheme()=when(this){
    StudioTheme.AMOLED->darkColorScheme(primary=Color(0xFFC5B5FF),background=Color.Black,surface=Color.Black,surfaceVariant=Color(0xFF242435),onSurface=Color(0xFFF5F3FF))
    StudioTheme.DARK->darkColorScheme(primary=Color(0xFFC5B5FF),background=Color(0xFF111522),surface=Color(0xFF171C2A))
    StudioTheme.LIGHT->lightColorScheme(primary=Color(0xFF5640A4),background=Color(0xFFF6F5FC),surface=Color(0xFFFFFFFF))
}
@Composable internal fun RingPreview(rings:DualRings,lang:StudioLanguage){
    val caption=lang.text("Statik ekran örneği; fiziksel LED değil","Static screen sample; not physical LEDs")
    val a=ColorMath.hex(rings.first.color);val b=ColorMath.hex(rings.second.color)
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
        Canvas(Modifier.fillMaxWidth().height(144.dp).semantics { contentDescription="$caption. LED 1 $a ${rings.first.brightness}%. LED 2 $b ${rings.second.brightness}%." }){
            val r=minOf(size.width/7,size.height/3)
            listOf(rings.first,rings.second).forEachIndexed{i,ring->
                val center=Offset(size.width*(if(i==0) .32f else .68f),size.height/2)
                drawCircle(Color(0xFF222735),r*1.23f,center)
                drawCircle(ring.output().uiColor(),r,center,style=Stroke(r*.20f))
                drawCircle(Color(0xFF101420),r*.70f,center)
            }
        }
        Text(caption,style=MaterialTheme.typography.bodySmall)
        Text("LED 1 $a · ${rings.first.brightness}%  |  LED 2 $b · ${rings.second.brightness}%",style=MaterialTheme.typography.bodyMedium)
    }
}
@Composable private fun LockNotice(l:StudioLanguage){Card(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
    Text(l.text("Fiziksel LED kontrolü kilitli","Physical LED control locked"),style=MaterialTheme.typography.titleMedium)
    Text(l.text("Firmware, yetkili kimlik, zaman aşımı, kapatma ve geri yükleme doğrulanmadı.","Firmware, authorized identity, timeout, stop and restoration are unverified."))
    Button(onClick={},enabled=false){Text(l.text("Fiziksel LED testi","Physical LED test"))}
}}}
@Composable fun StudioScreen(identity:DeviceIdentity,status:DiagnosticSnapshot,busy:Boolean,permissionMessage:Boolean?,refresh:()->Unit,requestPermission:()->Unit,
    language:StudioLanguage,theme:StudioTheme,onLanguage:(StudioLanguage)->Unit,onTheme:(StudioTheme)->Unit,
    preferenceReceipts:Map<PreferenceKey,CoalescingPreferenceIo.Receipt> = emptyMap(), preferenceActionsEnabled:Boolean = false,
    retryPreference:(PreferenceKey,CoalescingPreferenceIo.Receipt)->Unit = { _,_ -> },
    readStates:Map<PreferenceKey,PreferenceReadRecovery.State> = emptyMap(), retryRead:(PreferenceKey)->Unit = {},
    readDelayed:Set<PreferenceKey> = emptySet(), writeDelayed:Set<PreferenceKey> = emptySet(),
    reclaimPreferenceOwner:(()->Unit)? = null,
    readOrigins:Map<PreferenceKey,PreferenceValueSource> = emptyMap()){
    var pageName by rememberSaveable { mutableStateOf(StudioPage.HOME.name) }
    val page=StudioPage.valueOf(pageName)
    var model by remember { mutableStateOf(StudioUiState()) }
    val l=language
    val frames=PreferenceKey.values().associateWith { key ->
        val displayed=when(key){PreferenceKey.LANGUAGE->language.name;PreferenceKey.THEME->theme.name}
        PreferenceFrame.resolve(preferenceActionsEnabled,displayed,preferenceReceipts[key]?.value,
            readStates[key]==PreferenceReadRecovery.State.READY,readOrigins[key])
    }
    MaterialTheme(colorScheme=theme.scheme()){
        Scaffold(modifier=Modifier.fillMaxSize(),bottomBar={NavigationBar {
            StudioPage.values().forEach{p-> NavigationBarItem(selected=page==p,onClick={pageName=p.name},icon={Text(when(p){StudioPage.HOME->"⌂";StudioPage.EFFECTS->"◉";StudioPage.STUDIO->"◈";StudioPage.AUTOMATION->"◇";StudioPage.SETTINGS->"⚙"})},label={Text(l.page(p),maxLines=2)},alwaysShowLabel=true) }
        }}){padding->
            key(page){Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
                Text(stringResource(R.string.app_name),modifier=Modifier.semantics { heading() },style=MaterialTheme.typography.headlineMedium)
                Text("V${BuildConfig.VERSION_NAME} · ${l.page(page)}",style=MaterialTheme.typography.labelLarge)
                if(frames.values.any{!it.showSelected}) Text(
                    l.text("Dil ve/veya tema geçici ya da önceki değerle gösteriliyor; tercih henüz doğrulanmadı.",
                        "Language and/or theme uses a provisional or previous value; preference not yet confirmed."),
                    modifier=Modifier.semantics { liveRegion = LiveRegionMode.Polite },style=MaterialTheme.typography.bodySmall)
                when(page){
                    StudioPage.HOME->{
                        Card(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                            Text(l.text("40 mod · 30 statik · 2 sembolik · 8 ertelenen","40 modes · 30 static · 2 symbolic · 8 deferred"),style=MaterialTheme.typography.titleMedium)
                            RingPreview(model.catalogPreview,l)
                            Button(onClick={pageName=StudioPage.EFFECTS.name}){Text(l.text("Efekt galerisi","Effect gallery"))}
                        }}
                        DiagnosticsPanel(identity,status,busy,permissionMessage,refresh,requestPermission,l)
                    }
                    StudioPage.EFFECTS->CatalogPanel(model,{model=it},l)
                    StudioPage.STUDIO->{ManualPanel(model,{model=it},l);HorizontalDivider();RgbDevicePreviewPanel(model.manual.first.color,model.manual.first.brightness,l);HorizontalDivider();TimelinePanel(l)}
                    StudioPage.AUTOMATION->AutomationPanel(l)
                    StudioPage.SETTINGS->{
                        Text(l.text("Dil","Language"),style=MaterialTheme.typography.titleMedium)
                        Column(verticalArrangement=Arrangement.spacedBy(4.dp)){StudioLanguage.values().forEach{v->FilterChip(selected=frames.getValue(PreferenceKey.LANGUAGE).showSelected&&l==v,enabled=preferenceActionsEnabled,onClick={onLanguage(v)},label={Text(if(v==StudioLanguage.TR) "Türkçe" else "English")})}}
                        Text(l.text("Tema","Theme"),style=MaterialTheme.typography.titleMedium)
                        Column(verticalArrangement=Arrangement.spacedBy(4.dp)){StudioTheme.values().forEach{v->FilterChip(selected=frames.getValue(PreferenceKey.THEME).showSelected&&theme==v,enabled=preferenceActionsEnabled,onClick={onTheme(v)},label={Text(when(v){StudioTheme.AMOLED->"AMOLED";StudioTheme.DARK->l.text("Koyu","Dark");StudioTheme.LIGHT->l.text("Açık","Light")})})}}
                        PreferenceStatusPanel(preferenceReceipts,preferenceActionsEnabled,retryPreference,l,readStates,retryRead,readDelayed,writeDelayed,reclaimPreferenceOwner,frames)
                        Text(l.text("Dil ve tema için yerel kayıt kullanılır. Efektler manuel ve çevrimdışı.","Language and theme use local storage. Effects are manual and offline."))
                    }
                }
                LockNotice(l)
            }}
        }
    }
}
@Composable private fun PreferenceStatusPanel(receipts:Map<PreferenceKey,CoalescingPreferenceIo.Receipt>,
    actionsEnabled:Boolean,retry:(PreferenceKey,CoalescingPreferenceIo.Receipt)->Unit,l:StudioLanguage,
    readStates:Map<PreferenceKey,PreferenceReadRecovery.State>,retryRead:(PreferenceKey)->Unit,
    readDelayed:Set<PreferenceKey>,writeDelayed:Set<PreferenceKey>,reclaimPreferenceOwner:(()->Unit)?,
    frames:Map<PreferenceKey,PreferenceFrame>){
    Card(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(l.text("Tercih kayıt durumu","Preference save status"),modifier=Modifier.semantics { heading() },style=MaterialTheme.typography.titleMedium)
        if (!actionsEnabled) Text(l.text("Bu pencere etkin tercih düzenleyicisi değil; son gösterilen durum güncel olmayabilir.", "This window is not the active preference editor; the last displayed status may be stale."),modifier=Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        if (!actionsEnabled && reclaimPreferenceOwner != null) OutlinedButton(onClick=reclaimPreferenceOwner){
            Text(l.text("Bu pencerede tercih düzenlemeyi etkinleştir","Enable preference editing in this window"))
        }
        PreferenceKey.values().forEach { key ->
            val receipt=receipts[key]
            val label=when(key){PreferenceKey.LANGUAGE->l.text("Dil","Language");PreferenceKey.THEME->l.text("Tema","Theme")}
            val frame=frames.getValue(key)
            val statusLabel=if(frame.statusCurrent) label else l.text("$label (son görülen)","$label (last observed)")
            val readState=readStates[key]
            val readMessage=when(readState){
                null->l.text("Tercih henüz yüklenmedi","Preference not loaded yet")
                PreferenceReadRecovery.State.PENDING->if(key in readDelayed) l.text("Okuma gecikti; sonuç henüz bilinmiyor","Read delayed; result not yet known") else l.text("Tercih yükleniyor","Loading preference")
                PreferenceReadRecovery.State.READY->l.text("Tercih değeri hazır","Preference value ready")
                PreferenceReadRecovery.State.FAILED->l.text("Tercih okunamadı; gösterilen değer doğrulanmadı","Preference read failed; displayed value unconfirmed")
                PreferenceReadRecovery.State.EXHAUSTED->l.text("Okuma yeniden denemesi kullanıldı","Read retry used")
            }
            Text("$statusLabel: $readMessage",modifier=Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            val origin=frame.source
            val sourceMessage=when(origin){
                PreferenceValueSource.STORAGE_VALUE->l.text("Yerel kayıt API'sinden okundu; disk kalıcılığı doğrulanmadı","Read from local storage API; disk durability unverified")
                PreferenceValueSource.MISSING_DEFAULT->l.text("Kayıt yok; varsayılan değer gösteriliyor","No stored value; showing default")
                PreferenceValueSource.INVALID_DEFAULT->l.text("Kayıt geçersiz; varsayılan değer gösteriliyor","Invalid stored value; showing default")
                PreferenceValueSource.PROCESS_SELECTION->l.text("Bu süreçte kabul edilen son seçim; yazma durumuna bakın","Latest admitted selection in this process; see write status")
                PreferenceValueSource.UNCONFIRMED->l.text("Gösterilen değer henüz doğrulanmadı","Displayed value not yet confirmed")
                PreferenceValueSource.STALE->l.text("Etkin olmayan pencere veya ilk görünüm; değer doğrulanmadı","Inactive window or initial view; value unconfirmed")
            }
            Text("$label: $sourceMessage",modifier=Modifier.semantics { liveRegion = LiveRegionMode.Polite },style=MaterialTheme.typography.bodySmall)
            if(readState==PreferenceReadRecovery.State.FAILED) OutlinedButton(enabled=actionsEnabled,onClick={retryRead(key)}){
                Text(l.text("$label okumasını yeniden dene","Retry $label read"))
            }
            val message=when(receipt?.state){
                null->l.text("Bu oturumda yazma sonucu yok","No write result in this session")
                CoalescingPreferenceIo.State.PENDING->if(key in writeDelayed) l.text("Yazma gecikti; işlem iptal edilmedi","Write delayed; operation not cancelled") else l.text("Yazma sonucu bekleniyor","Waiting for write result")
                CoalescingPreferenceIo.State.COMMIT_CONFIRMED->l.text("Yazma işlemi onaylandı","Write acknowledged")
                CoalescingPreferenceIo.State.FAILED->if(receipt.retried) l.text("Yazma doğrulanamadı; yeniden deneme kullanıldı","Write unconfirmed; retry used") else l.text("Yazma doğrulanamadı","Write unconfirmed")
            }
            Text("$statusLabel: $message",modifier=Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            if(receipt!=null && receipt.canRetry) OutlinedButton(enabled=actionsEnabled,onClick={retry(key,receipt)}){
                Text(l.text("$label kaydını yeniden dene","Retry $label save"))
            }
        }
        Text(l.text("Değer kaynağı ve yazma sonucu ayrı bilgilerdir; yeniden başlatma sonrası kalıcılık garantisi değildir.","Value source and write result are separate; neither guarantees persistence after restart."),style=MaterialTheme.typography.bodySmall)
    }}
}
@Composable private fun DiagnosticsPanel(id:DeviceIdentity,status:DiagnosticSnapshot,busy:Boolean,msg:Boolean?,refresh:()->Unit,request:()->Unit,l:StudioLanguage){
    Card(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(l.text("Salt okunur tanılama","Read-only diagnostics"),style=MaterialTheme.typography.titleLarge)
        SelectionContainer{Text("${id.model} · ${id.device} · API ${id.sdk}\n${id.display}\n${id.incremental}\n${id.fingerprint}")}
        Text(l.text("Cihaz sınıfı","Device class")+": "+status.match.name)
        Text(l.text("Shizuku yetkisi","Shizuku privilege")+": "+status.privilege.name)
        Text("Binder: ${status.binder.name}")
        Text(l.text("Servisin varlığı fiziksel kontrol kanıtı değildir.","Service presence is not proof of physical control."))
        if(busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        Button(onClick=refresh,enabled=!busy){Text(l.text("Yenile","Refresh"))}
        OutlinedButton(onClick=request,enabled=!busy&&status.match==DeviceMatch.TARGET_CANDIDATE&&status.privilege==Privilege.DENIED){Text(l.text("Shizuku izni iste","Request Shizuku permission"))}
        msg?.let{Text(if(it)l.text("İzin isteği gönderildi","Permission requested")else l.text("İzin isteği mümkün değil","Permission request unavailable"))}
    }}
}
@Composable private fun CatalogPanel(model:StudioUiState,update:(StudioUiState)->Unit,l:StudioLanguage){
    var catName by rememberSaveable{mutableStateOf("ALL")};var kindName by rememberSaveable{mutableStateOf("ALL")}
    val cat=EffectCategory.values().firstOrNull{it.name==catName};val kind=EffectKind.values().firstOrNull{it.name==kindName}
    Text(l.text("Efekt galerisi","Effect gallery"),modifier=Modifier.semantics { heading() },style=MaterialTheme.typography.titleLarge)
    val all=l.text("Tümü","All")
    ChoiceMenu(l.text("Kategori","Category"),catName,listOf("ALL" to all)+EffectCategory.values().map{it.name to l.category(it)}){catName=it}
    ChoiceMenu(l.text("Durum","Status"),kindName,listOf("ALL" to all)+EffectKind.values().map{it.name to l.kind(it)}){kindName=it}
    val matches=StudioPresentation.visible(cat,kind)
    Text("${matches.size} / 40")
    Card(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        val e=model.effect
        Text(StudioPresentation.title(e,l),style=MaterialTheme.typography.titleLarge)
        Text(l.kind(e.kind))
        if(e !in matches) Text(l.text("Seçili örnek mevcut filtrenin dışında.","Selected sample is outside the current filter."))
        when(e.kind){
            EffectKind.STATIC_PALETTE->{RingPreview(model.catalogPreview,l);Text("${model.sample+1} / ${e.tiles.size}");Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                OutlinedButton(onClick={update(model.chooseSample(model.sample-1))},enabled=model.sample>0){Text(l.text("Önceki","Previous"))}
                OutlinedButton(onClick={update(model.chooseSample(model.sample+1))},enabled=model.sample+1<e.tiles.size){Text(l.text("Sonraki","Next"))}
            }}
            EffectKind.SYMBOLIC_ONLY->MorsePanel(e.id,l)
            EffectKind.DEFERRED->Text(l.text("Bu mod henüz uygulanmadı.","This mode is not implemented yet."))
        }
    }}
    matches.forEach{e->OutlinedButton(modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),onClick={update(model.select(e.id))}){Text("${StudioPresentation.title(e,l)} · ${l.kind(e.kind)}${if(model.selected==e.id) " ✓" else ""}")}}
}
@Composable private fun ChoiceMenu(label:String,value:String,options:List<Pair<String,String>>,choose:(String)->Unit){
    var open by remember{mutableStateOf(false)}
    Box{OutlinedButton(onClick={open=true}){Text("$label: ${options.first{it.first==value}.second}")};DropdownMenu(expanded=open,onDismissRequest={open=false}){options.forEach{(key,title)->DropdownMenuItem(text={Text(title)},onClick={choose(key);open=false})}}}
}
@Composable private fun MorsePanel(id:EffectId,l:StudioLanguage){
    var input by rememberSaveable{mutableStateOf("SOS")}
    if(id==EffectId.MORSE_CODE) OutlinedTextField(value=input,onValueChange={if(it.length<=32)input=it},label={Text(l.text("Metin (A–Z, 0–9)","Text (A–Z, 0–9)"))},singleLine=true)
    val timeline=if(id==EffectId.SOS)MorseModel.sos()else StudioPresentation.morse(input)
    if(timeline==null)Text(l.text("Geçersiz metin veya sınır aşıldı","Invalid text or limit exceeded")) else SelectionContainer{Text("${timeline.notation}\n${timeline.totalUnits} ${l.text("sembolik birim","symbolic units")}")}
    Text(l.text("Yalnızca sembolik gösterim; oynatma yok.","Symbolic notation only; no playback."))
}
@Composable private fun ManualPanel(model:StudioUiState,update:(StudioUiState)->Unit,l:StudioLanguage){
    Text(l.text("Manuel renk stüdyosu","Manual color studio"),modifier=Modifier.semantics { heading() },style=MaterialTheme.typography.titleLarge)
    RingPreview(model.manual,l)
    RingSide.values().forEach{side->
        val ring=if(side==RingSide.FIRST)model.manual.first else model.manual.second
        val name=if(side==RingSide.FIRST)"LED 1" else "LED 2"
        Text("$name · ${ColorMath.hex(ring.color)} · ${ring.brightness}%")
        // Explicit color confirmation, no timer or rapid sequence.
        var hex by remember(ring.color){mutableStateOf(ColorMath.hex(ring.color))}
        val parsed=runCatching{ColorMath.parseHex(hex)}.getOrNull()
        OutlinedTextField(value=hex,onValueChange={if(it.length<=7)hex=it},label={Text("$name HEX")},singleLine=true,isError=parsed==null)
        Button(onClick={parsed?.let{update(model.chooseColor(side,it))}},enabled=parsed!=null){Text(l.text("Rengi uygula","Apply color"))}
        var brightness by remember(ring.brightness){mutableFloatStateOf(ring.brightness.toFloat())}
        Slider(value=brightness,onValueChange={brightness=it},valueRange=0f..20f,steps=19,modifier=Modifier.semantics{contentDescription="$name ${l.text("önizleme parlaklığı","preview brightness")}"})
        OutlinedButton(onClick={update(model.chooseBrightness(side,brightness.toInt()))}){Text(l.text("Parlaklığı uygula","Apply brightness")+" (${brightness.toInt()}%)")}
    }
    Text(l.text("Sabit RGB aracı","Solid RGB tool"),style=MaterialTheme.typography.titleMedium)
    OutlinedButton(onClick={update(model.solidColor(model.manual.first.color))}){Text(l.text("LED 1 rengini iki halkaya uygula","Apply LED 1 color to both rings"))}
    Button(onClick={update(model.clearManual())}){Text(l.text("Önizlemeyi temizle","Clear preview"))}
    Text(l.text("%0–20 yalnızca ekran örneği sınırıdır.","0–20% is a screen-preview limit only."))
}

/** Explicit schematic preview, independent from the read-only device diagnostics. */
@Composable private fun RgbDevicePreviewPanel(color:Rgb,brightness:Int,l:StudioLanguage){
    var selected by rememberSaveable { mutableStateOf("poco-x8-pro-max") }
    val profiles=remember { RgbOnlyPreview.profiles() }
    val options=listOf("generic" to l.text("Genel ekran örneği","Generic screen sample"))+
        profiles.map{it.id to (it.label+if(it.evidence==RgbEvidence.WAIT_RGB) " · WAIT_RGB" else "")}
    val key=if(options.any{it.first==selected}) selected else "generic"
    val sample=RgbOnlyPreview.sample(key,color,brightness.coerceIn(0,20))
    Card(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(l.text("RGB cihaz önizlemesi","RGB device preview"),style=MaterialTheme.typography.titleMedium)
        Text(l.text("Araştırma profili seçimi; cihaz tespiti veya donanım uyumluluğu değildir.","Research profile selection; not device detection or hardware compatibility."))
        ChoiceMenu(l.text("Profil","Profile"),key,options){selected=it}
        Text(sample.profile?.label ?: l.text("Genel ekran örneği","Generic screen sample"))
        sample.profile?.productCode?.let { Text(l.text("Belgeli ürün kodu (çalışma anı kimliği değil): ","Documented product code (not runtime identity): ")+it) }
        Canvas(Modifier.fillMaxWidth().height(72.dp).semantics { contentDescription=l.text("Statik RGB ekran örneği","Static RGB screen sample") }){
            val c=sample.displayColor.uiColor()
            val r=minOf(size.width,size.height)*.30f
            val x=size.width/2
            val y=size.height/2
            val w=r*.17f
            fun line(ax:Float,ay:Float,bx:Float,by:Float) = drawLine(c,Offset(x+ax*r,y+ay*r),Offset(x+bx*r,y+by*r),strokeWidth=w)
            when(sample.geometry){
                RgbGeometry.X_RGB, RgbGeometry.STRIP_RGB, RgbGeometry.DIGITS_03,
                RgbGeometry.MECHA_LOOP, RgbGeometry.FOUR_STRIPS,
                RgbGeometry.EAGLE_EYE, RgbGeometry.EAGLE_EYE_FAN, RgbGeometry.FAN_LOGO_X, RgbGeometry.CROSSHAIR_STRIPS, RgbGeometry.HALO_FAN_TRIGGERS, RgbGeometry.FLASH_RING, RgbGeometry.FRAME_FAN_LOGO_TRIGGERS, RgbGeometry.FAN_RING ->
                    RgbSchematic.segments(sample.geometry).forEach { line(it.ax,it.ay,it.bx,it.by) }
                RgbGeometry.GENERIC -> drawCircle(c,r,style=Stroke(w))
                RgbGeometry.DUAL_RING -> listOf(-1.15f,1.15f).forEach { drawCircle(c,r*.8f,Offset(x+it*r,y),style=Stroke(w)) }
                RgbGeometry.LOGO -> { line(-1f,-.6f,0f,.5f); line(0f,.5f,1f,-.6f); line(0f,.5f,0f,1f) }
                RgbGeometry.TRIANGLE -> { line(-1f,-.7f,1f,-.7f); line(1f,-.7f,0f,.95f); line(0f,.95f,-1f,-.7f) }
                RgbGeometry.WINDOW -> drawRect(c,Offset(x-r,y-r*.6f),Size(2*r,1.2f*r),style=Stroke(w))
                RgbGeometry.GAMING -> { drawCircle(c,r*.65f,style=Stroke(w)); line(-1.4f,-.9f,-1.4f,.9f); line(1.4f,-.9f,1.4f,.9f) }
            }
        }
        Text(l.text("Şematik biçim (gerçek yerleşim veya bağımsız bölge değil): ","Schematic shape (not actual layout or independent zones): ")+sample.geometry.name)
        Text(l.text("LED 1 manuel rengi · ","LED 1 manual color · ")+ColorMath.hex(color)+" · "+sample.brightness+"%")
        Text(l.text("Yetkili API doğrulanmadı · Fiziksel LED kilitli","Authorized API unverified · Physical LED locked"))
    }}
}
