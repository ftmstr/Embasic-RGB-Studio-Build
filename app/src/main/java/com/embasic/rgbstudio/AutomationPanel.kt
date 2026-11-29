package com.embasic.rgbstudio

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.embasic.rgbstudio.animation.*

/** Manual, disposable synthetic scenarios. No Android permission or event source is attached. */
@Composable internal fun AutomationPanel(l:StudioLanguage){
    var consent by remember { mutableStateOf(MockConsent()) }
    var enabled by remember { mutableStateOf(false) }
    var thermalOk by remember { mutableStateOf(true) }
    var battery by remember { mutableStateOf(80) }
    var result by remember { mutableStateOf<MockDecision?>(null) }
    val rules=remember { listOf(
        MockRule(MockSource.NOTIFICATION,EffectId.FOREST,app=MockApp.CHAT),
        MockRule(MockSource.BATTERY,EffectId.AMBER_WARNING,battery=BatterySignal.LOW),
        MockRule(MockSource.BATTERY,EffectId.ICE,battery=BatterySignal.FULL),
        MockRule(MockSource.MUSIC,EffectId.OCEAN,musicThreshold=70),
        MockRule(MockSource.TIMER,EffectId.GALAXY,window=MinuteWindow(0,120))) }
    fun evaluate(events:List<MockEvent>){result=MockAutomation.decide(events,rules,consent,MockSafety(true,enabled,battery,thermalOk),1000)}
    Card(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
        Text(l.text("Yapay olay laboratuvarı","Synthetic event laboratory"),style=MaterialTheme.typography.titleLarge)
        Text(l.text("Gerçek bildirim, ses veya cihaz olayı okunmaz. Yalnızca tek seferlik renk paleti önerisi.","No real notification, audio or device event is read. One-shot palette suggestion only."))
        MockSource.values().forEach { source ->
            val label=when(source){MockSource.NOTIFICATION->l.text("Bildirim","Notification");MockSource.BATTERY->l.text("Batarya","Battery");MockSource.MUSIC->l.text("Müzik","Music");MockSource.TIMER->l.text("Zamanlayıcı","Timer")}
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(label);Switch(checked=consent.allows(source),onCheckedChange={v->consent=when(source){MockSource.NOTIFICATION->consent.copy(notification=v);MockSource.BATTERY->consent.copy(battery=v);MockSource.MUSIC->consent.copy(music=v);MockSource.TIMER->consent.copy(timer=v)};result=null})}
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(l.text("Yapay değerlendirmeyi etkinleştir","Enable mock evaluation"));Switch(enabled,onCheckedChange={enabled=it;result=null})}
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(l.text("Yapay termal durum normal","Mock thermal state normal"));Switch(thermalOk,onCheckedChange={thermalOk=it;result=null})}
        Text(l.text("Yapay batarya","Mock battery")+": $battery%")
        Slider(value=battery.toFloat(),onValueChange={battery=it.toInt();result=null},valueRange=0f..100f,steps=99)
        val notification=MockEvent.Notification(MockApp.CHAT,1000)
        val low=MockEvent.Battery(BatterySignal.LOW,15,1000)
        val music=MockEvent.Music(80,20,30,1000)
        val timer=MockEvent.Timer(60,1000)
        listOf(l.text("Yapay bildirim","Mock notification") to listOf(notification),l.text("Yapay düşük batarya","Mock low battery") to listOf(low),l.text("Yapay müzik seviyesi","Mock music level") to listOf(music),l.text("Yapay zaman penceresi","Mock time window") to listOf(timer),l.text("Çakışan dört olay","Four competing events") to listOf(notification,low,music,timer)).forEach { (label,events)->OutlinedButton(onClick={evaluate(events)},modifier=Modifier.fillMaxWidth()){Text(label)} }
        result?.let { d->Text(when(d.outcome){MockOutcome.SAFETY_BLOCKED->l.text("Güvenlik engeli","Safety blocked");MockOutcome.NO_MATCH->l.text("Eşleşme yok","No match");MockOutcome.SUGGESTION_ONLY->l.text("Yalnızca öneri","Suggestion only")},style=MaterialTheme.typography.titleMedium)
            d.effect?.let{ id->val spec=EffectCatalog.get(id);Text(if(l==StudioLanguage.TR)spec.titleTr else spec.titleEn);RingPreview(spec.tile(0),l)} }
        OutlinedButton(onClick={consent=MockConsent();enabled=false;thermalOk=true;battery=80;result=null}){Text(l.text("Yapay oturumu temizle","Clear mock session"))}
        Text(l.text("Gerçek otomasyon ve fiziksel çıkış devre dışı.","Real automation and physical output disabled."))
    }}
}
