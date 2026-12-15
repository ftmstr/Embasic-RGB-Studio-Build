package com.embasic.rgbstudio.hardware

fun main() {
    var count = 0
    fun test(name: String, body: () -> Unit) { body(); count++; println("PASS $name") }
    val a = Rgb(0, 0, 255); val b = Rgb(255, 0, 0)
    val valid = Frame(a, a, 20, 1000)
    test("invalid RGB rejected") { check(runCatching { Rgb(-1, 0, 0) }.isFailure) }
    test("invalid brightness rejected") { check(runCatching { Frame(a, b, 101, 100) }.isFailure) }
    test("invalid duration rejected") { check(runCatching { Frame(a, b, 20, 0) }.isFailure) }
    test("unsupported apply unavailable") { check(UnsupportedHardwareBackend().apply(valid) == Outcome.UNAVAILABLE) }
    test("unsupported stop not falsely confirmed") { check(UnsupportedHardwareBackend().stop() == Outcome.UNAVAILABLE) }
    test("simulation not physical") { check(!SimulationBackend().capabilities.physicalVerified) }
    test("simulation static state and stop") { val s = SimulationBackend(); check(s.apply(Frame(a,b,10,1000)) == Outcome.SIMULATED); check(s.current?.second == b); s.stop(); check(s.current == null) }
    test("probe allowed only inside envelope") { check(ProbePolicy.allows(valid, true, true, true)) }
    test("permission denied") { check(!ProbePolicy.allows(valid, false, true, true)) }
    test("unknown device profile denied") { check(!ProbePolicy.allows(valid, true, false, true)) }
    test("thermal unavailable or unsafe denied") { check(!ProbePolicy.allows(valid, true, true, false)) }
    test("independent colors denied in initial probe") { check(!ProbePolicy.allows(valid.copy(second=b), true, true, true)) }
    test("excess brightness denied") { check(!ProbePolicy.allows(valid.copy(brightness=21), true, true, true)) }
    test("excess duration denied") { check(!ProbePolicy.allows(valid.copy(durationMs=1001), true, true, true)) }
    val d = DeviceIdentity("Xiaomi", "POCO", "2602BPC18G", "dash", 36, "build/fingerprint", "OS", "build")
    val candidate = DeviceMatch.TARGET_CANDIDATE
    val authorized = Privilege.ADB_AUTHORIZED
    val snapshot = DiagnosticSnapshot(candidate, authorized, BinderState.PRESENT_UNVERIFIED)
    test("global model candidate") { check(DeviceMatcher.classify(d) == candidate) }
    test("marketing name candidate") { check(DeviceMatcher.classify(d.copy(model="POCO X8 Pro Max")) == candidate) }
    test("China variant candidate only") { check(DeviceMatcher.classify(d.copy(model="Redmi Turbo 5 Max", brand="Redmi")) == candidate) }
    test("Android 17 candidate not verified") { check(DeviceMatcher.classify(d.copy(sdk=37)) == candidate) }
    test("sibling not target") { check(DeviceMatcher.classify(d.copy(device="klee")) == DeviceMatch.SIBLING_ONLY) }
    test("wrong codename rejected") { check(DeviceMatcher.classify(d.copy(device="other")) == DeviceMatch.UNKNOWN) }
    test("wrong manufacturer rejected") { check(DeviceMatcher.classify(d.copy(manufacturer="other")) == DeviceMatch.UNKNOWN) }
    test("wrong model rejected") { check(DeviceMatcher.classify(d.copy(model="other")) == DeviceMatch.UNKNOWN) }
    test("empty fingerprint rejected") { check(DeviceMatcher.classify(d.copy(fingerprint="")) == DeviceMatch.UNKNOWN) }
    test("old Android rejected") { check(DeviceMatcher.classify(d.copy(sdk=35)) == DeviceMatch.UNKNOWN) }
    test("offline privilege") { check(PrivilegePolicy.classify(false,2000,true)==Privilege.OFFLINE) }
    test("root rejected even if granted") { check(PrivilegePolicy.classify(true,0,true)==Privilege.ROOT_REJECTED) }
    test("other UID rejected") { check(PrivilegePolicy.classify(true,1000,true)==Privilege.OTHER_UID) }
    test("unknown UID rejected") { check(PrivilegePolicy.classify(true,null,true)==Privilege.ERROR) }
    test("ADB denied") { check(PrivilegePolicy.classify(true,2000,false)==Privilege.DENIED) }
    test("ADB authorized") { check(PrivilegePolicy.classify(true,2000,true)==authorized) }
    test("inspection requires candidate and ADB") { check(mayInspect(candidate,authorized)); check(!mayInspect(candidate,Privilege.DENIED)); check(!mayInspect(DeviceMatch.SIBLING_ONLY,authorized)) }
    test("missing binder") { check(classifyBinder(false,false,null)==BinderState.MISSING) }
    test("dead binder") { check(classifyBinder(true,false,LIGHTS_DESCRIPTOR)==BinderState.DEAD) }
    test("wrong binder descriptor") { check(classifyBinder(true,true,"other")==BinderState.DESCRIPTOR_MISMATCH) }
    test("present binder is not hardware proof") { check(classifyBinder(true,true,LIGHTS_DESCRIPTOR)==BinderState.PRESENT_UNVERIFIED) }
    test("all physical evidence defaults blocked") { val b=StaticProbeGate.blockers(snapshot,valid,true,true); check(b.containsAll(setOf(ProbeBlock.FIRMWARE_UNVERIFIED,ProbeBlock.CALLER_UNVERIFIED,ProbeBlock.TIMEOUT_UNVERIFIED,ProbeBlock.STOP_UNVERIFIED,ProbeBlock.RESTORE_UNVERIFIED,ProbeBlock.TRANSPORT_DISABLED))) }
    test("even asserted evidence never unlocks transport") { check(StaticProbeGate.blockers(snapshot,valid,true,true,ProbeEvidence(true,true,true,true,true))==setOf(ProbeBlock.TRANSPORT_DISABLED)) }
    test("unsafe thermal and battery block") { val b=StaticProbeGate.blockers(snapshot,valid,false,false); check(ProbeBlock.THERMAL in b && ProbeBlock.BATTERY in b) }
    test("black probe rejected") { check(ProbeBlock.FRAME in StaticProbeGate.blockers(snapshot,Frame(Rgb.OFF,Rgb.OFF,20,1000),true,true)) }
    test("split probe rejected") { check(ProbeBlock.FRAME in StaticProbeGate.blockers(snapshot,valid.copy(second=b),true,true)) }
    test("read only backend cannot write") { check(ReadOnlyHardwareBackend().apply(valid)==Outcome.REJECTED) }
    test("read only backend cannot assert off") { check(ReadOnlyHardwareBackend().stop()==Outcome.UNAVAILABLE && !ReadOnlyHardwareBackend().capabilities.physicalVerified) }
    test("RGB-only catalog exact count and unique IDs") { val p=RgbOnlyPreview.profiles(); check(p.size==51 && p.map{it.id}.distinct().size==51) }
    test("RGB-only documented and wait counts") { val p=RgbOnlyPreview.profiles(); check(p.count{it.evidence==RgbEvidence.RGB_DOCUMENTED}==50 && p.count{it.evidence==RgbEvidence.WAIT_RGB}==1) }
    test("RGB-only all profiles remain locked") { RgbOnlyPreview.profiles().forEach { p-> val s=RgbOnlyPreview.sample(p.id,a,20); check(s.physicalLocked && !s.runtimeVerified && !s.authorizedApiVerified) } }
    test("RGB-only explicit selection") { check(RgbOnlyPreview.sample("poco-x8-pro-max",a,20).profile?.productCode=="2602BPC18G") }
    test("RGB-only unknown and marketing name fallback") { listOf(null,"unknown","POCO X8 Pro Max","2602BPC18G").forEach { check(RgbOnlyPreview.sample(it,a,20).profile==null) } }
    test("RGB-only wait fallback") { check(RgbOnlyPreview.sample("infinix-note-40-pro-5g",a,20).profile==null) }
    test("RGB-only brightness range rejects") { listOf(-1,21,100).forEach { check(runCatching { RgbOnlyPreview.sample(null,a,it) }.isFailure) } }
    test("RGB-only zero is screen black") { check(RgbOnlyPreview.sample(null,a,0).displayColor==Rgb.OFF) }
    test("RGB-only bounded screen scaling") { check(RgbOnlyPreview.sample(null,Rgb(255,128,0),20).displayColor==Rgb(51,25,0)) }
    test("RGB-only no change to physical gate") { check(ReadOnlyHardwareBackend().apply(valid)==Outcome.REJECTED && ProbeBlock.TRANSPORT_DISABLED in StaticProbeGate.blockers(snapshot,valid,true,true,ProbeEvidence(true,true,true,true,true))) }
    test("RGB projection twenty codes") { check(RgbOnlyPreview.profiles().count{it.productCode!=null}==20) }
    test("RGB projection ASUS codes") { val p=RgbOnlyPreview.profiles().associateBy{it.id}; check(p["asus-rog-phone-6"]?.productCode=="AI2201" && p["asus-rog-phone-7"]?.productCode=="AI2205" && p["asus-rog-phone-8"]?.productCode=="AI2401") }
    test("RGB geometry types") { check(RgbOnlyPreview.profiles().map{it.geometry}.toSet()==RgbGeometry.values().toSet()) }
    test("RGB geometry fallback") { listOf(null,"unknown","infinix-note-40-pro-5g","AI2201").forEach{check(RgbOnlyPreview.sample(it,a,20).geometry==RgbGeometry.GENERIC)} }
    test("RGB geometry known triangle") { check(RgbOnlyPreview.sample("black-shark-4-pro",a,20).geometry==RgbGeometry.TRIANGLE) }
    test("RGB all geometry remains locked and static") { RgbOnlyPreview.profiles().forEach{val s=RgbOnlyPreview.sample(it.id,a,0);check(s.physicalLocked && !s.runtimeVerified && !s.authorizedApiVerified && s.displayColor==Rgb.OFF)} }
    test("RGB new model research codes") { val p=RgbOnlyPreview.profiles().associateBy{it.id}; check(p["lenovo-legion-y90"]?.productCode=="L71061" && p["black-shark-5"]?.productCode=="SHARK PAR-H0") }
    test("RGB newly documented schematic assignments") { val p=RgbOnlyPreview.profiles().associateBy{it.id}; check(p["poco-x8-pro"]?.geometry==RgbGeometry.DUAL_RING && listOf("asus-rog-phone-7","asus-rog-phone-8","lenovo-legion-y90").all{p[it]?.geometry==RgbGeometry.LOGO}) }
    test("RGB new profiles do not identify devices") { listOf("L71061","SHARK PAR-H0","Lenovo Legion Y90 (China)","Black Shark 5 (standard)").forEach{check(RgbOnlyPreview.sample(it,a,20).profile==null)} }
    test("RGB new profiles physical lock") { listOf("lenovo-legion-y90","black-shark-5").forEach{val s=RgbOnlyPreview.sample(it,a,20);check(s.profile!=null && s.physicalLocked && !s.runtimeVerified && !s.authorizedApiVerified)} }
    test("RGB nubia model codes and RGB-only geometry") { val p=RgbOnlyPreview.profiles().associateBy{it.id}; check(p["nubia-neo-3-5g"]?.productCode=="Z2464N" && p["nubia-neo-3-gt-5g"]?.productCode=="Z2465N" && p["nubia-neo-3-5g"]?.geometry==RgbGeometry.STRIP_RGB && p["nubia-neo-3-gt-5g"]?.geometry==RgbGeometry.DIGITS_03) }
    test("RGB nubia product codes do not identify hardware") { listOf("Z2464N","Z2465N","nubia Neo 3 5G (Z2464N)","nubia Neo 3 GT 5G (Z2465N)","nubia Neo 3 GT 5G (standard Z2465N)","nubia Neo 3 GT 5G Free Fire Edition").forEach{check(RgbOnlyPreview.sample(it,a,20).profile==null)} }
    test("RGB nubia preview remains locked") { listOf("nubia-neo-3-5g","nubia-neo-3-gt-5g").forEach{val s=RgbOnlyPreview.sample(it,a,20); check(s.profile!=null && s.physicalLocked && !s.runtimeVerified && !s.authorizedApiVerified)} }
    test("RGB additional ASUS logo schematics") { val p=RgbOnlyPreview.profiles().associateBy{it.id}; check(listOf("asus-rog-phone","asus-rog-phone-ii","asus-rog-phone-5","asus-rog-phone-5s","asus-rog-phone-6d").all{p[it]?.geometry==RgbGeometry.LOGO}) }
    test("RGB F4 GT X shape") { check(RgbOnlyPreview.sample("poco-f4-gt",a,20).geometry==RgbGeometry.X_RGB && RgbSchematic.segments(RgbGeometry.X_RGB).size==2) }
    test("RGB nubia only documented elements") { check(RgbSchematic.segments(RgbGeometry.STRIP_RGB).size==1 && RgbSchematic.segments(RgbGeometry.DIGITS_03).size==8) }
    test("RGB schematic normalized and immutable lock") { listOf("poco-f4-gt","nubia-neo-3-5g","nubia-neo-3-gt-5g").forEach{val s=RgbOnlyPreview.sample(it,a,20); check(s.physicalLocked && !s.runtimeVerified && !s.authorizedApiVerified); check(RgbSchematic.segments(s.geometry).all { seg->listOf(seg.ax,seg.ay,seg.bx,seg.by).all { it.isFinite() && it in -1f..1f } })} }
    test("RGB invalid schematic coordinate rejected") { check(runCatching{RgbPreviewSegment(Float.NaN,0f,0f,0f)}.isFailure && runCatching{RgbPreviewSegment(-1.1f,0f,0f,0f)}.isFailure) }
    test("RGB unsupported variant fallback") { listOf("nubia-neo-3-gt-5g-free-fire","nubia Neo 3 GT 5G Free Fire Edition","Z2465N",null).forEach { val s=RgbOnlyPreview.sample(it,a,20); check(s.geometry==RgbGeometry.GENERIC && s.physicalLocked && RgbSchematic.segments(s.geometry).isEmpty()) } }
    test("RGB ROG3 logo schematics") { check(listOf("asus-rog-phone-3","asus-rog-phone-3-strix-edition").all{RgbOnlyPreview.sample(it,a,20).geometry==RgbGeometry.LOGO}) }
    test("RGB Neo5 research profiles") { val p=RgbOnlyPreview.profiles().associateBy{it.id}; check(p["nubia-neo-5-5g"]?.productCode=="Z2571N" && p["nubia-neo-5-gt"]?.productCode=="Z2570N" && p["nubia-neo-5-5g"]?.geometry==RgbGeometry.EAGLE_EYE && p["nubia-neo-5-gt"]?.geometry==RgbGeometry.EAGLE_EYE_FAN) }
    test("RGB new product codes never select profiles") { listOf("Z2571N","Z2570N","X6873","infinix-gt-30-pro-blade-white","infinix-gt-30-pro-shadow-ash").forEach{check(RgbOnlyPreview.sample(it,a,20).profile==null)} }
    test("RGB Mecha and Dark Flare geometry") { check(RgbOnlyPreview.sample("infinix-gt-20-pro",a,20).geometry==RgbGeometry.MECHA_LOOP && RgbOnlyPreview.sample("infinix-gt-30-pro",a,20).geometry==RgbGeometry.FOUR_STRIPS && RgbOnlyPreview.sample("infinix-gt-30-pro",a,20).profile?.productCode=="X6873") }
    test("RGB new segments are normalized") { check(RgbSchematic.segments(RgbGeometry.MECHA_LOOP).size==5 && RgbSchematic.segments(RgbGeometry.FOUR_STRIPS).size==4); listOf(RgbGeometry.MECHA_LOOP,RgbGeometry.FOUR_STRIPS).forEach{g->check(RgbSchematic.segments(g).all{seg->listOf(seg.ax,seg.ay,seg.bx,seg.by).all{it.isFinite() && it in -1f..1f}})} }
    test("RGB REDMAGIC9 schematic only") { val s=RgbOnlyPreview.sample("redmagic-9-pro",a,20); check(s.geometry==RgbGeometry.GAMING && s.physicalLocked && !s.runtimeVerified && !s.authorizedApiVerified) }
    test("RGB Neo5 schematic inventory") { val p=RgbOnlyPreview.profiles(); check(p.size==51 && p.count{it.geometry==RgbGeometry.GENERIC}==13 && p.map{it.geometry}.toSet().size==19) }
    test("RGB Neo5 schematic normalized and distinct") { val eye=RgbSchematic.segments(RgbGeometry.EAGLE_EYE); val fan=RgbSchematic.segments(RgbGeometry.EAGLE_EYE_FAN); check(eye.size==7 && fan.size==12 && eye!=fan); (eye+fan).forEach{check(it.ax!=it.bx || it.ay!=it.by)} }
    test("RGB Neo5 schematic remains locked") { listOf("nubia-neo-5-5g","nubia-neo-5-gt").forEach{val s=RgbOnlyPreview.sample(it,a,20);check(s.physicalLocked && !s.runtimeVerified && !s.authorizedApiVerified)} }
    test("RGB REDMAGIC10 non-Japan static motif") { val p=RgbOnlyPreview.sample("redmagic-10-pro",a,20); check(p.geometry==RgbGeometry.FAN_LOGO_X && p.profile?.label=="REDMAGIC 10 Pro (not Japan)" && p.profile?.productCode==null && p.physicalLocked && !p.runtimeVerified && !p.authorizedApiVerified) }
    test("RGB REDMAGIC10 normalized distinct segments") { val s=RgbSchematic.segments(RgbGeometry.FAN_LOGO_X); check(s.size==11 && s.toSet().size==11); s.forEach{check(it.ax!=it.bx || it.ay!=it.by)}; check(s[7].bx==s[0].ax && s[7].by==s[0].ay) }
    test("RGB REDMAGIC10 Japan and names do not select") { listOf("redmagic-10-pro-japan","REDMAGIC 10 Pro","REDMAGIC 10 Pro (not Japan)","redmagic-10-pro-dusk",null).forEach { val s=RgbOnlyPreview.sample(it,a,20); check(s.profile==null && s.geometry==RgbGeometry.GENERIC && s.physicalLocked) } }
    test("RGB GT50 research code and static motif") { val s=RgbOnlyPreview.sample("infinix-gt-50-pro",a,20); check(s.profile?.productCode=="X6891" && s.geometry==RgbGeometry.CROSSHAIR_STRIPS && s.physicalLocked && !s.runtimeVerified && !s.authorizedApiVerified) }
    test("RGB GT50 four distinct normalized strips") { val s=RgbSchematic.segments(RgbGeometry.CROSSHAIR_STRIPS); check(s.size==4 && s.toSet().size==4); s.forEach{check(it.ax!=it.bx || it.ay!=it.by); check(it.ax*it.bx>0 && it.ay*it.by>0)}; check(s!=RgbSchematic.segments(RgbGeometry.FOUR_STRIPS)) }
    test("RGB GT50 code and unknown variant do not select") { listOf("X6891","Infinix GT 50 Pro","infinix-gt-50-pro-unknown",null).forEach { val s=RgbOnlyPreview.sample(it,a,20); check(s.profile==null && s.geometry==RgbGeometry.GENERIC && s.physicalLocked) } }
    test("RGB REDMAGIC12 research motif remains locked") { val s=RgbOnlyPreview.sample("redmagic-12-pro",a,20); check(s.profile?.id=="redmagic-12-pro" && s.profile?.productCode==null && s.geometry==RgbGeometry.HALO_FAN_TRIGGERS && s.physicalLocked && !s.runtimeVerified && !s.authorizedApiVerified) }
    test("RGB REDMAGIC12 halo fan and trigger segments") { val s=RgbSchematic.segments(RgbGeometry.HALO_FAN_TRIGGERS); check(s.size==18 && s.toSet().size==18); s.forEach{check(it.ax!=it.bx || it.ay!=it.by)}; listOf(s.take(8),s.drop(8).take(8)).forEach { ring -> ring.indices.forEach { i -> val p=ring[i]; val n=ring[(i+1)%ring.size]; check(p.bx==n.ax && p.by==n.ay) } }; check(s[16].ax==s[16].bx && s[17].ax==s[17].bx && s[16].by<s[17].ay) }
    test("RGB REDMAGIC12 unsupported labels do not select") { listOf("REDMAGIC 12 Pro","redmagic-12-pro-unknown",null).forEach { val s=RgbOnlyPreview.sample(it,a,20); check(s.profile==null && s.geometry==RgbGeometry.GENERIC && s.physicalLocked) }; check(RgbOnlyPreview.sample("redmagic-11-air",a,20).geometry==RgbGeometry.GENERIC) }
    test("RGB REDMAGIC10 Air research ring remains locked") { val s=RgbOnlyPreview.sample("redmagic-10-air",a,20); check(s.profile?.id=="redmagic-10-air" && s.profile?.productCode==null && s.geometry==RgbGeometry.FLASH_RING && s.physicalLocked && !s.runtimeVerified && !s.authorizedApiVerified) }
    test("RGB REDMAGIC10 Air single closed ring") { val s=RgbSchematic.segments(RgbGeometry.FLASH_RING); check(s.size==8 && s.toSet().size==8); s.indices.forEach { i -> val p=s[i]; val n=s[(i+1)%s.size]; check(p.ax!=p.bx || p.ay!=p.by); check(p.bx==n.ax && p.by==n.ay); check(p.ax<0f && p.bx<0f && p.ay<0f && p.by<0f) }; check(s!=RgbSchematic.segments(RgbGeometry.FAN_LOGO_X)) }
    test("RGB REDMAGIC10 Air unsupported labels do not select") { listOf("REDMAGIC 10 Air","redmagic-10-air-unknown",null).forEach { val s=RgbOnlyPreview.sample(it,a,20); check(s.profile==null && s.geometry==RgbGeometry.GENERIC && s.physicalLocked) }; check(RgbOnlyPreview.sample("redmagic-11-air",a,20).geometry==RgbGeometry.GENERIC) }
    test("RGB REDMAGIC11 Pro research motif remains locked") { val s=RgbOnlyPreview.sample("redmagic-11-pro",a,20); check(s.profile?.id=="redmagic-11-pro" && s.profile?.productCode==null && s.geometry==RgbGeometry.FRAME_FAN_LOGO_TRIGGERS && s.physicalLocked && !s.runtimeVerified && !s.authorizedApiVerified) }
    test("RGB REDMAGIC11 Pro frame fan logo trigger segments") { val s=RgbSchematic.segments(RgbGeometry.FRAME_FAN_LOGO_TRIGGERS); check(s.size==12 && s.toSet().size==12); s.forEach{check(it.ax!=it.bx || it.ay!=it.by); check(listOf(it.ax,it.ay,it.bx,it.by).all{v->v in -1f..1f})}; val ring=s.take(8); ring.indices.forEach { i -> val p=ring[i]; val n=ring[(i+1)%ring.size]; check(p.bx==n.ax && p.by==n.ay) }; check(s[8].ay==s[8].by && s[9].ax==s[10].ax && s[9].by<s[10].ay && s[11].ax==s[11].bx && s[11].ax!=s[9].ax) }
    test("RGB REDMAGIC11 Pro unsupported labels do not select") { listOf("REDMAGIC 11 Pro","redmagic-11-pro-unknown",null).forEach { val s=RgbOnlyPreview.sample(it,a,20); check(s.profile==null && s.geometry==RgbGeometry.GENERIC && s.physicalLocked) }; check(RgbOnlyPreview.sample("redmagic-11-air",a,20).geometry==RgbGeometry.GENERIC); check(RgbOnlyPreview.sample("redmagic-10s-pro",a,20).geometry==RgbGeometry.FAN_RING); check(RgbOnlyPreview.sample("redmagic-11s-pro",a,20).geometry==RgbGeometry.FRAME_FAN_LOGO_TRIGGERS) }
    test("RGB REDMAGIC10S Pro conservative fan ring locked") { val s=RgbOnlyPreview.sample("redmagic-10s-pro",a,20); check(s.profile?.id=="redmagic-10s-pro" && s.profile?.productCode==null && s.geometry==RgbGeometry.FAN_RING && s.physicalLocked && !s.runtimeVerified && !s.authorizedApiVerified) }
    test("RGB REDMAGIC10S Pro single fan motif distinct from flash ring") { val s=RgbSchematic.segments(RgbGeometry.FAN_RING); check(s.size==8 && s.toSet().size==8); s.indices.forEach { i -> val p=s[i]; val n=s[(i+1)%s.size]; check(p.ax!=p.bx || p.ay!=p.by); check(p.bx==n.ax && p.by==n.ay); check(listOf(p.ax,p.ay,p.bx,p.by).all{v->v in -1f..1f}) }; check(s!=RgbSchematic.segments(RgbGeometry.FLASH_RING)) }
    test("RGB REDMAGIC11S Pro corrected frame motif remains locked") { val s=RgbOnlyPreview.sample("redmagic-11s-pro",a,20); check(s.profile?.id=="redmagic-11s-pro" && s.profile?.productCode==null && s.geometry==RgbGeometry.FRAME_FAN_LOGO_TRIGGERS && s.physicalLocked && !s.runtimeVerified && !s.authorizedApiVerified); check(RgbSchematic.segments(s.geometry).size==12); check(RgbOnlyPreview.sample("redmagic-9-pro",a,20).geometry==RgbGeometry.GAMING) }
    test("RGB REDMAGIC S models unsupported variants do not select") { listOf("REDMAGIC 10S Pro","REDMAGIC 11S Pro","redmagic-10s-pro-unknown","redmagic-11s-pro-unknown",null).forEach { val s=RgbOnlyPreview.sample(it,a,20); check(s.profile==null && s.geometry==RgbGeometry.GENERIC && s.physicalLocked) }; check(RgbOnlyPreview.sample("redmagic-11-air",a,20).geometry==RgbGeometry.GENERIC) }
    test("RGB REDMAGIC9S Pro reuses conservative gaming motif locked") { val s=RgbOnlyPreview.sample("redmagic-9s-pro",a,20); check(s.profile?.id=="redmagic-9s-pro" && s.profile?.productCode==null && s.geometry==RgbGeometry.GAMING && s.physicalLocked && !s.runtimeVerified && !s.authorizedApiVerified); check(RgbOnlyPreview.sample("redmagic-9-pro",a,20).geometry==s.geometry) }
    test("RGB Legion Duel2 research code and logo remain locked") { val s=RgbOnlyPreview.sample("lenovo-legion-phone-duel-2",a,20); check(s.profile?.id=="lenovo-legion-phone-duel-2" && s.profile?.productCode=="L70081" && s.geometry==RgbGeometry.LOGO && s.physicalLocked && !s.runtimeVerified && !s.authorizedApiVerified); check(RgbOnlyPreview.sample("lenovo-legion-phone-duel",a,20).geometry==s.geometry) }
    test("RGB reused motifs do not enable aliases or deferred profiles") { listOf("REDMAGIC 9S Pro","Lenovo Legion Phone Duel 2","L70081","redmagic-9s-pro-unknown","lenovo-legion-phone-duel-2-unknown",null).forEach { val s=RgbOnlyPreview.sample(it,a,20); check(s.profile==null && s.geometry==RgbGeometry.GENERIC && s.physicalLocked) }; listOf("redmagic-11-air","tecno-pova-5-pro-5g").forEach{check(RgbOnlyPreview.sample(it,a,20).geometry==RgbGeometry.GENERIC)} }
    test("Offline optional service absent") { check(LocalRuntime.attempt("offline") { throw NoClassDefFoundError("optional") }=="offline") }
    test("Offline optional service exception") { check(!LocalRuntime.attempt(false) { throw IllegalStateException("binder dead") }) }
    test("Offline fatal error not swallowed") { check(runCatching { LocalRuntime.attempt(false) { throw AssertionError("fatal") } }.exceptionOrNull() is AssertionError) }
    test("Offline subscriptions rollback partial registration") { val events=mutableListOf<String>(); val s=LocalSubscriptions.install(LocalSubscriptions.Hook({events.add("a+")},{events.add("a-")}),LocalSubscriptions.Hook({events.add("b+");throw IllegalStateException()},{events.add("b-")}),LocalSubscriptions.Hook({events.add("c+")},{events.add("c-")})); check(s==null && events==listOf("a+","b+","b-","a-")) }
    test("Offline subscriptions close idempotent and reverse") { val events=mutableListOf<String>(); val s=checkNotNull(LocalSubscriptions.install(LocalSubscriptions.Hook({events.add("a+")},{events.add("a-")}),LocalSubscriptions.Hook({events.add("b+")},{events.add("b-");throw NoClassDefFoundError()}))); s.close();s.close();check(events==listOf("a+","b+","b-","a-")) }
    test("Offline diagnostic epoch rejects stale binder result") { val e=DiagnosticEpoch();val old=e.ticket();check(e.accepts(old));e.invalidate();check(!e.accepts(old)&&e.accepts(e.ticket())) }
    test("Offline diagnostic epoch rejects results after dispose") { val e=DiagnosticEpoch();val old=e.ticket();e.dispose();check(!e.active&&!e.accepts(old)&&!e.accepts(e.ticket())) }
    test("Offline local preferences adapter restores across instances") { val data=mutableMapOf<String,String>();val store = { LocalStringPreferences({data[it]},{k,v->data[k]=v}) };val first=store();check(first.read("language")==null&&first.write("language","EN")&&first.write("theme","DARK"));val next=store();check(next.read("language")=="EN"&&next.read("theme")=="DARK") }
    test("Offline local preferences read failure fallback") { val s=LocalStringPreferences({throw ClassCastException("wrong type")},{_,_->});check(s.read("language")==null&&s.read("theme")==null) }
    test("Offline local preferences write failure does not escape") { val s=LocalStringPreferences({null},{_,_->throw IllegalStateException("storage unavailable")});check(!s.write("theme","DARK")) }
    test("Probe deadline admits only one worker") { val g=DiagnosticProbeGate(5000); val t=checkNotNull(g.begin(0)); check(g.begin(1)==null); check(g.finish(t,4999)==DiagnosticProbeGate.Completion.ACCEPT); check(g.begin(5000)!=null) }
    test("Probe deadline expires exactly at boundary") { val g=DiagnosticProbeGate(5000); val t=checkNotNull(g.begin(10)); check(!g.expire(t,5009)); check(g.expire(t,5010)); check(g.timedOut); check(!g.expire(t,5011)) }
    test("Probe timeout retains admission until actual completion") { val g=DiagnosticProbeGate(5000); val t=checkNotNull(g.begin(0)); check(g.expire(t,5000)); repeat(1000){check(g.begin(6000L+it)==null)}; check(g.finish(t,8000)==DiagnosticProbeGate.Completion.EXPIRED); check(!g.timedOut && g.begin(8001)!=null) }
    test("Probe completion checks deadline without timer callback") { val g=DiagnosticProbeGate(5000); val t=checkNotNull(g.begin(100)); check(g.finish(t,5100)==DiagnosticProbeGate.Completion.EXPIRED) }
    test("Probe duplicate completion cannot release newer worker") { val g=DiagnosticProbeGate(5000); val a=checkNotNull(g.begin(0)); check(g.finish(a,1)==DiagnosticProbeGate.Completion.ACCEPT); val b=checkNotNull(g.begin(2)); check(g.finish(a,3)==DiagnosticProbeGate.Completion.IGNORED); check(!g.expire(a,9000)); check(g.begin(4)==null); check(g.finish(b,5)==DiagnosticProbeGate.Completion.ACCEPT) }
    test("Probe disposed gate rejects callbacks and admission") { val g=DiagnosticProbeGate(5000); val t=checkNotNull(g.begin(0)); g.dispose(); check(g.begin(1)==null && !g.expire(t,5000)); check(g.finish(t,5001)==DiagnosticProbeGate.Completion.IGNORED); g.dispose() }
    test("Probe submission failure releases only its ticket") { val g=DiagnosticProbeGate(5000); val t=checkNotNull(g.begin(0)); check(g.finish(t,0)==DiagnosticProbeGate.Completion.ACCEPT); val n=checkNotNull(g.begin(1)); check(n!=t && g.finish(t,2)==DiagnosticProbeGate.Completion.IGNORED) }
    test("Probe deadline configuration rejects nonpositive values") { check(runCatching{DiagnosticProbeGate(0)}.exceptionOrNull() is IllegalArgumentException); check(runCatching{DiagnosticProbeGate(-1)}.exceptionOrNull() is IllegalArgumentException) }
    test("Process admits one owner") { val g=ProcessProbeAdmission(); val a=g.newOwner(); val b=g.newOwner(); val t=checkNotNull(g.acquire(a)); check(g.acquire(a)==null && g.acquire(b)==null); check(g.release(t)); check(g.acquire(b)!=null) }
    test("Process retirement retains lease across recreation") { val g=ProcessProbeAdmission(); val a=g.newOwner(); val t=checkNotNull(g.acquire(a)); g.retire(a); repeat(1000){val b=g.newOwner(); check(g.acquire(b)==null); g.retire(b)}; check(g.release(t)); check(g.acquire(a)==null); check(g.acquire(g.newOwner())!=null) }
    test("Process stale release cannot free successor") { val g=ProcessProbeAdmission(); val a=g.newOwner(); val t=checkNotNull(g.acquire(a)); check(g.release(t)); val n=checkNotNull(g.acquire(a)); check(!g.release(t) && g.acquire(a)==null); check(g.release(n)) }
    test("Process foreign owner and lease rejected") { val g=ProcessProbeAdmission(); val h=ProcessProbeAdmission(); val a=g.newOwner(); val b=h.newOwner(); val t=checkNotNull(g.acquire(a)); val u=checkNotNull(h.acquire(b)); check(g.acquire(b)==null && !g.release(u)); h.retire(a); check(g.release(t) && g.acquire(a)!=null) }
    test("Process retire idle owner is idempotent") { val g=ProcessProbeAdmission(); val a=g.newOwner(); g.retire(a); g.retire(a); check(g.acquire(a)==null); check(g.acquire(g.newOwner())!=null) }
    test("Process submission rejection permits next owner") { val g=ProcessProbeAdmission(); val t=checkNotNull(g.acquire(g.newOwner())); check(g.release(t)); check(g.acquire(g.newOwner())!=null) }
    test("Process simultaneous admission has one winner") { val g=ProcessProbeAdmission(); val start=java.util.concurrent.CountDownLatch(1); val done=java.util.concurrent.CountDownLatch(8); val wins=java.util.concurrent.ConcurrentLinkedQueue<ProcessProbeAdmission.Lease>(); repeat(8){ val owner=g.newOwner(); Thread { try { if(start.await(5,java.util.concurrent.TimeUnit.SECONDS)) g.acquire(owner)?.let{wins.add(it)} } finally { done.countDown() } }.apply{isDaemon=true;start()} }; start.countDown(); check(done.await(5,java.util.concurrent.TimeUnit.SECONDS)); check(wins.size==1); check(g.release(wins.single())) }
    test("Process worker exception releases lease in finally") { val g=ProcessProbeAdmission(); val t=checkNotNull(g.acquire(g.newOwner())); check(runCatching { try { throw IllegalStateException("probe") } finally { check(g.release(t)) } }.exceptionOrNull() is IllegalStateException); check(g.acquire(g.newOwner())!=null) }
    test("Callback only current session accepted") { val f=DiagnosticCallbackFence(PermissionRequestCodes()); val a=checkNotNull(f.open()); check(f.accepts(a)&&f.open()==null); f.close(a); val b=checkNotNull(f.open()); check(!f.accepts(a)&&f.accepts(b)) }
    test("Callback rollback fences old session") { val f=DiagnosticCallbackFence(PermissionRequestCodes()); val a=checkNotNull(f.open()); f.close(a); check(!f.accepts(a)&&f.beginPermission(a)==null) }
    test("Callback stale close cannot retire successor") { val f=DiagnosticCallbackFence(PermissionRequestCodes()); val a=checkNotNull(f.open()); f.close(a); val b=checkNotNull(f.open()); f.close(a); check(f.accepts(b)) }
    test("Callback permission single pending and exact code") { val f=DiagnosticCallbackFence(PermissionRequestCodes()); val a=checkNotNull(f.open()); val c=checkNotNull(f.beginPermission(a)); check(f.beginPermission(a)==null&&!f.finishPermission(a,c+1)); check(f.finishPermission(a,c)&&!f.finishPermission(a,c)); check(f.beginPermission(a)!=c) }
    test("Callback old permission rejected across owners") { val codes=PermissionRequestCodes(); val f=DiagnosticCallbackFence(codes); val a=checkNotNull(f.open()); val c=checkNotNull(f.beginPermission(a)); f.close(a); val g=DiagnosticCallbackFence(codes); val b=checkNotNull(g.open()); val d=checkNotNull(g.beginPermission(b)); check(c!=d&&!g.finishPermission(b,c)&&!f.finishPermission(a,c)); check(g.finishPermission(b,d)) }
    test("Callback binder death cancels only current request") { val f=DiagnosticCallbackFence(PermissionRequestCodes()); val a=checkNotNull(f.open()); val c=checkNotNull(f.beginPermission(a)); f.cancelPermission(a); val d=checkNotNull(f.beginPermission(a)); check(c!=d&&!f.finishPermission(a,c)&&f.finishPermission(a,d)) }
    test("Callback request failure consumes code without reuse") { val f=DiagnosticCallbackFence(PermissionRequestCodes()); val a=checkNotNull(f.open()); val c=checkNotNull(f.beginPermission(a)); check(f.finishPermission(a,c)); check(f.beginPermission(a)==c+1) }
    test("Callback allocator exhausts without wrapping") { val c=PermissionRequestCodes(Int.MAX_VALUE); check(c.allocate()==Int.MAX_VALUE&&c.allocate()==null&&c.allocate()==null); check(runCatching{PermissionRequestCodes(0)}.exceptionOrNull() is IllegalArgumentException) }
    test("Preference delayed read cannot replace new choice") { val r=PreferenceRevision();val a=r.issue(PreferenceKey.LANGUAGE);val b=r.issue(PreferenceKey.LANGUAGE);check(!r.accepts(a)&&r.accepts(b)) }
    test("Preference revisions independent by key") { val r=PreferenceRevision();val a=r.issue(PreferenceKey.LANGUAGE);val b=r.issue(PreferenceKey.THEME);r.issue(PreferenceKey.LANGUAGE);check(!r.accepts(a)&&r.accepts(b)) }
    test("Preference disposed callbacks rejected") { val r=PreferenceRevision();val a=r.issue(PreferenceKey.THEME);r.dispose();check(!r.accepts(a)&&runCatching{r.issue(PreferenceKey.THEME)}.isFailure) }
    test("Preference commit false is reported") { var result:Boolean?=null;val io=PreferenceIo(java.util.concurrent.Executor{it.run()},{null},{_,_->false});check(io.write(PreferenceKey.THEME,"DARK"){result=it});check(result==false) }
    test("Preference read and write errors isolated") { var read="unset";var write=true;val io=PreferenceIo(java.util.concurrent.Executor{it.run()},{throw ClassCastException()},{_,_->throw IllegalStateException()});check(io.read(PreferenceKey.LANGUAGE){read=it?:"fallback"});check(io.write(PreferenceKey.THEME,"DARK"){write=it});check(read=="fallback"&&!write) }
    test("Preference rejected executor never runs storage") { var touched=false;val io=PreferenceIo(java.util.concurrent.Executor{throw java.util.concurrent.RejectedExecutionException()},{touched=true;null},{_,_->touched=true;true});check(!io.read(PreferenceKey.LANGUAGE){error("callback")});check(!io.write(PreferenceKey.THEME,"DARK"){error("callback")});check(!touched) }
    test("Preference worker FIFO and off caller") { val e=preferenceExecutor();try{val caller=Thread.currentThread();val data=mutableMapOf<PreferenceKey,String>();val seen=java.util.concurrent.ConcurrentLinkedQueue<String>();val done=java.util.concurrent.CountDownLatch(3);val io=PreferenceIo(e,{check(Thread.currentThread()!==caller);data[it]},{k,v->check(Thread.currentThread()!==caller);data[k]=v;true});check(io.write(PreferenceKey.THEME,"DARK"){seen.add(it.toString());done.countDown()});check(io.write(PreferenceKey.THEME,"LIGHT"){seen.add(it.toString());done.countDown()});check(io.read(PreferenceKey.THEME){seen.add(it?:"null");done.countDown()});check(done.await(5,java.util.concurrent.TimeUnit.SECONDS)&&seen.toList()==listOf("true","true","LIGHT"))}finally{e.shutdownNow()} }
    test("Preference queue bounded without caller fallback") { val e=preferenceExecutor();val entered=java.util.concurrent.CountDownLatch(1);val release=java.util.concurrent.CountDownLatch(1);try{e.execute{entered.countDown();release.await(5,java.util.concurrent.TimeUnit.SECONDS)};check(entered.await(5,java.util.concurrent.TimeUnit.SECONDS));repeat(16){e.execute{}};var called=false;val io=PreferenceIo(e,{called=true;null},{_,_->called=true;true});check(!io.read(PreferenceKey.THEME){called=true}&&!called);check(e.queue.size==16)}finally{release.countDown();e.shutdown();check(e.awaitTermination(5,java.util.concurrent.TimeUnit.SECONDS))} }
    test("Coalescing burst writes only latest per key") { val tasks=mutableListOf<Runnable>();val writes=mutableListOf<String>();val receipts=mutableListOf<Int>();val io=CoalescingPreferenceIo(java.util.concurrent.Executor{tasks.add(it)},{null},{_,v->writes.add(v);true});repeat(1000){i->check(io.write(PreferenceKey.THEME,"v$i"){check(it);receipts.add(i)})};check(tasks.size==1&&writes.isEmpty());tasks.removeAt(0).run();check(writes==listOf("v999")&&receipts==listOf(999)) }
    test("Coalescing independent keys and bounded read slots") { val tasks=mutableListOf<Runnable>();val writes=mutableMapOf<PreferenceKey,String>();val seen=mutableListOf<String?>();val io=CoalescingPreferenceIo(java.util.concurrent.Executor{tasks.add(it)},{null},{k,v->writes[k]=v;true});repeat(1000){i->for(k in PreferenceKey.values()){check(io.write(k,"${k.name}$i"){});check(io.read(k){seen.add(it)})}};check(tasks.size==1);tasks.removeAt(0).run();check(writes.size==2&&writes[PreferenceKey.LANGUAGE]=="LANGUAGE999"&&writes[PreferenceKey.THEME]=="THEME999"&&seen==listOf("LANGUAGE999","THEME999")) }
    test("Coalescing active commit preserves successor") { val e=preferenceExecutor();val entered=java.util.concurrent.CountDownLatch(1);val release=java.util.concurrent.CountDownLatch(1);val done=java.util.concurrent.CountDownLatch(1);val writes=java.util.concurrent.ConcurrentLinkedQueue<String>();try{val caller=Thread.currentThread();val io=CoalescingPreferenceIo(e,{null},{_,v->check(Thread.currentThread()!==caller);writes.add(v);if(v=="first"){entered.countDown();check(release.await(5,java.util.concurrent.TimeUnit.SECONDS))};true});check(io.write(PreferenceKey.THEME,"first"){});check(entered.await(5,java.util.concurrent.TimeUnit.SECONDS));repeat(1000){check(io.write(PreferenceKey.THEME,"v$it"){if(it)done.countDown()})};release.countDown();check(done.await(5,java.util.concurrent.TimeUnit.SECONDS));check(writes.toList()==listOf("first","v999"))}finally{release.countDown();e.shutdown();check(e.awaitTermination(5,java.util.concurrent.TimeUnit.SECONDS))} }
    test("Coalescing failed commit retains session desired value") { val tasks=mutableListOf<Runnable>();val io=CoalescingPreferenceIo(java.util.concurrent.Executor{tasks.add(it)},{"old"},{_,_->false});var saved=true;var read:String?=null;check(io.write(PreferenceKey.THEME,"new"){saved=it});tasks.removeAt(0).run();check(!saved);check(io.read(PreferenceKey.THEME){read=it});tasks.removeAt(0).run();check(read=="new") }
    test("Coalescing initial read uses backend and isolates error") { val tasks=mutableListOf<Runnable>();val seen=mutableListOf<String?>();val io=CoalescingPreferenceIo(java.util.concurrent.Executor{tasks.add(it)},{if(it==PreferenceKey.THEME)throw ClassCastException() else "EN"},{_,_->true});for(k in PreferenceKey.values())check(io.read(k){seen.add(it)});tasks.removeAt(0).run();check(seen==listOf("EN",null)) }
    test("Coalescing rejected submission restores prior desired") { val tasks=mutableListOf<Runnable>();var reject=false;val io=CoalescingPreferenceIo(java.util.concurrent.Executor{if(reject)throw java.util.concurrent.RejectedExecutionException();tasks.add(it)},{null},{_,_->true});check(io.write(PreferenceKey.THEME,"old"){});tasks.removeAt(0).run();reject=true;check(!io.write(PreferenceKey.THEME,"new"){error("unexpected")});reject=false;var seen:String?=null;check(io.read(PreferenceKey.THEME){seen=it});tasks.removeAt(0).run();check(seen=="old") }
    test("Coalescing callback exception does not wedge drain") { val tasks=mutableListOf<Runnable>();var seen:String?=null;val io=CoalescingPreferenceIo(java.util.concurrent.Executor{tasks.add(it)},{null},{_,_->true});check(io.write(PreferenceKey.THEME,"DARK"){throw IllegalStateException()});check(io.read(PreferenceKey.THEME){seen=it});tasks.removeAt(0).run();check(seen=="DARK");check(io.write(PreferenceKey.THEME,"LIGHT"){});check(tasks.size==1) }
    test("Coalescing stale completion remains revision fenced") { val tasks=mutableListOf<Runnable>();val r=PreferenceRevision();val a=r.issue(PreferenceKey.THEME);val io=CoalescingPreferenceIo(java.util.concurrent.Executor{tasks.add(it)},{null},{_,_->true});var accepted=false;check(io.write(PreferenceKey.THEME,"old"){accepted=r.accepts(a)});val b=r.issue(PreferenceKey.THEME);tasks.removeAt(0).run();check(!accepted&&r.accepts(b));r.dispose();check(!r.accepts(b)) }
    test("Acknowledgement unknown pending confirmed") { val tasks=mutableListOf<Runnable>();val io=CoalescingPreferenceIo(java.util.concurrent.Executor{tasks.add(it)},{"old"},{_,_->true});val k=PreferenceKey.THEME;check(io.receipt(k)==null);check(io.write(k,"new"){});check(io.receipt(k)?.state==CoalescingPreferenceIo.State.PENDING);tasks.removeAt(0).run();check(io.receipt(k)?.state==CoalescingPreferenceIo.State.COMMIT_CONFIRMED&&io.receipt(k)?.value=="new") }
    test("Acknowledgement failure recoverable by replacement owner") { val tasks=mutableListOf<Runnable>();val io=CoalescingPreferenceIo(java.util.concurrent.Executor{tasks.add(it)},{null},{_,_->false});var old=0;var fresh=0;val a=io.observe{old++};check(io.write(PreferenceKey.THEME,"DARK"){});io.stopObserving(a);val b=io.observe{fresh++};tasks.removeAt(0).run();check(old==0&&fresh==1&&io.isObserving(b));check(io.receipt(PreferenceKey.THEME)?.state==CoalescingPreferenceIo.State.FAILED);io.stopObserving(b);val c=io.observe{};check(io.isObserving(c)&&io.receipt(PreferenceKey.THEME)?.value=="DARK") }
    test("Acknowledgement stale active completion cannot confirm successor") { val tasks=mutableListOf<Runnable>();val seen=mutableListOf<CoalescingPreferenceIo.State?>();lateinit var io:CoalescingPreferenceIo;val k=PreferenceKey.THEME;io=CoalescingPreferenceIo(java.util.concurrent.Executor{tasks.add(it)},{null},{_,v->if(v=="first"){check(io.write(k,"second"){});true}else false});var hints=0;var intermediate:CoalescingPreferenceIo.State?=null;io.observe{hints++;seen.add(io.receipt(k)?.state)};check(io.write(k,"first"){intermediate=io.receipt(k)?.state});tasks.removeAt(0).run();check(intermediate==CoalescingPreferenceIo.State.PENDING&&hints==1&&seen==listOf(CoalescingPreferenceIo.State.FAILED)&&io.receipt(k)?.value=="second") }
    test("Acknowledgement repeated equal value uses identity") { val tasks=mutableListOf<Runnable>();lateinit var io:CoalescingPreferenceIo;val k=PreferenceKey.THEME;var writes=0;var intermediate:CoalescingPreferenceIo.State?=null;io=CoalescingPreferenceIo(java.util.concurrent.Executor{tasks.add(it)},{null},{_,v->writes++;if(writes==1){check(io.write(k,v){});true}else false});check(io.write(k,"DARK"){intermediate=io.receipt(k)?.state});tasks.removeAt(0).run();check(intermediate==CoalescingPreferenceIo.State.PENDING&&writes==2&&io.receipt(k)?.state==CoalescingPreferenceIo.State.FAILED) }
    test("Acknowledgement coalesced callback and key isolation") { val tasks=mutableListOf<Runnable>();val io=CoalescingPreferenceIo(java.util.concurrent.Executor{tasks.add(it)},{null},{k,_->k==PreferenceKey.LANGUAGE});var dropped=0;var latest=0;check(io.write(PreferenceKey.THEME,"old"){dropped++});check(io.write(PreferenceKey.THEME,"new"){latest++});check(io.write(PreferenceKey.LANGUAGE,"EN"){});tasks.removeAt(0).run();check(dropped==0&&latest==1&&io.receipt(PreferenceKey.THEME)?.state==CoalescingPreferenceIo.State.FAILED&&io.receipt(PreferenceKey.LANGUAGE)?.state==CoalescingPreferenceIo.State.COMMIT_CONFIRMED) }
    test("Acknowledgement rejection restores exact prior receipt") { val tasks=mutableListOf<Runnable>();var reject=false;val io=CoalescingPreferenceIo(java.util.concurrent.Executor{if(reject)throw java.util.concurrent.RejectedExecutionException();tasks.add(it)},{null},{_,_->false});val k=PreferenceKey.THEME;check(io.write(k,"old"){});tasks.removeAt(0).run();val prior=io.receipt(k);reject=true;check(!io.write(k,"new"){error("callback")});check(io.receipt(k)===prior&&prior?.state==CoalescingPreferenceIo.State.FAILED) }
    test("Acknowledgement stale observer removal does not clear new owner") { val tasks=mutableListOf<Runnable>();val io=CoalescingPreferenceIo(java.util.concurrent.Executor{tasks.add(it)},{null},{_,_->true});var old=0;var fresh=0;val a=io.observe{old++};val b=io.observe{fresh++};io.stopObserving(a);check(!io.isObserving(a)&&io.isObserving(b));check(io.write(PreferenceKey.LANGUAGE,"EN"){});tasks.removeAt(0).run();check(old==0&&fresh==1);io.stopObserving(b);check(!io.isObserving(b)) }
    test("Acknowledgement observer exception isolated from receipt and callback") { val tasks=mutableListOf<Runnable>();val io=CoalescingPreferenceIo(java.util.concurrent.Executor{tasks.add(it)},{null},{_,_->true});io.observe{throw IllegalStateException("observer")};var done=false;check(io.write(PreferenceKey.THEME,"DARK"){done=it});tasks.removeAt(0).run();check(done&&io.receipt(PreferenceKey.THEME)?.state==CoalescingPreferenceIo.State.COMMIT_CONFIRMED);check(io.write(PreferenceKey.LANGUAGE,"EN"){});tasks.removeAt(0).run();check(io.receipt(PreferenceKey.LANGUAGE)?.state==CoalescingPreferenceIo.State.COMMIT_CONFIRMED) }
    test("Recovery only failed receipt can retry") { val tasks=mutableListOf<Runnable>();val k=PreferenceKey.THEME;val io=CoalescingPreferenceIo(java.util.concurrent.Executor{tasks.add(it)},{null},{_,_->true});val o=io.observe{};check(io.receipts().isEmpty());check(io.write(k,"DARK"){});val pending=checkNotNull(io.receipt(k));check(!pending.canRetry&&!io.retry(k,pending,o));tasks.removeAt(0).run();val ok=checkNotNull(io.receipt(k));check(!ok.canRetry&&!io.retry(k,ok,o)&&tasks.isEmpty()) }
    test("Recovery explicit retry confirms same value once") { val tasks=mutableListOf<Runnable>();val calls=mutableListOf<String>();val k=PreferenceKey.THEME;val io=CoalescingPreferenceIo(java.util.concurrent.Executor{tasks.add(it)},{null},{_,v->calls.add(v);calls.size==2});val o=io.observe{};check(io.write(k,"DARK"){});tasks.removeAt(0).run();val f=checkNotNull(io.receipt(k));check(f.canRetry&&calls.size==1&&tasks.isEmpty());check(io.retry(k,f,o));check(!io.retry(k,f,o));check(io.receipt(k)?.state==CoalescingPreferenceIo.State.PENDING);tasks.removeAt(0).run();check(calls==listOf("DARK","DARK")&&io.receipt(k)?.state==CoalescingPreferenceIo.State.COMMIT_CONFIRMED&&io.receipt(k)?.retried==true) }
    test("Recovery failed retry exhausts budget until new choice") { val tasks=mutableListOf<Runnable>();val k=PreferenceKey.THEME;val io=CoalescingPreferenceIo(java.util.concurrent.Executor{tasks.add(it)},{null},{_,_->false});val o=io.observe{};check(io.write(k,"DARK"){});tasks.removeAt(0).run();check(io.retry(k,checkNotNull(io.receipt(k)),o));tasks.removeAt(0).run();val f=checkNotNull(io.receipt(k));check(f.state==CoalescingPreferenceIo.State.FAILED&&f.retried&&!f.canRetry&&!io.retry(k,f,o)&&tasks.isEmpty());check(io.write(k,"LIGHT"){});tasks.removeAt(0).run();check(io.receipt(k)?.canRetry==true) }
    test("Recovery stale receipt cannot overwrite newer choice") { val tasks=mutableListOf<Runnable>();val k=PreferenceKey.THEME;val io=CoalescingPreferenceIo(java.util.concurrent.Executor{tasks.add(it)},{null},{_,_->false});val o=io.observe{};check(io.write(k,"DARK"){});tasks.removeAt(0).run();val old=checkNotNull(io.receipt(k));check(io.write(k,"LIGHT"){});check(!io.retry(k,old,o));tasks.removeAt(0).run();check(io.receipt(k)?.value=="LIGHT") }
    test("Recovery old owner cannot retry after replacement") { val tasks=mutableListOf<Runnable>();val k=PreferenceKey.THEME;val io=CoalescingPreferenceIo(java.util.concurrent.Executor{tasks.add(it)},{null},{_,_->false});val a=io.observe{};check(io.write(k,"DARK"){});tasks.removeAt(0).run();val f=checkNotNull(io.receipt(k));val b=io.observe{};check(!io.retry(k,f,a)&&io.retry(k,f,b));tasks.removeAt(0).run();io.stopObserving(b);check(!io.retry(k,checkNotNull(io.receipt(k)),b)) }
    test("Recovery rejected retry restores exact receipt") { val tasks=mutableListOf<Runnable>();var reject=false;val k=PreferenceKey.THEME;val io=CoalescingPreferenceIo(java.util.concurrent.Executor{if(reject)throw java.util.concurrent.RejectedExecutionException();tasks.add(it)},{null},{_,_->false});val o=io.observe{};check(io.write(k,"DARK"){});tasks.removeAt(0).run();val f=checkNotNull(io.receipt(k));reject=true;check(!io.retry(k,f,o)&&io.receipt(k)===f&&tasks.isEmpty());reject=false;check(io.retry(k,f,o));tasks.removeAt(0).run();check(io.receipt(k)?.retried==true) }
    test("Recovery snapshots immutable across independent key writes") { val tasks=mutableListOf<Runnable>();val io=CoalescingPreferenceIo(java.util.concurrent.Executor{tasks.add(it)},{null},{_,_->false});val k=PreferenceKey.THEME;val o=io.observe{};check(io.write(k,"DARK"){});val old=io.receipts();check(io.write(PreferenceKey.LANGUAGE,"EN"){});tasks.removeAt(0).run();check(old.size==1&&old[k]?.state==CoalescingPreferenceIo.State.PENDING);val f=checkNotNull(io.receipt(k));check(!io.retry(PreferenceKey.LANGUAGE,f,o)&&io.retry(k,f,o));tasks.removeAt(0).run();check(io.receipt(PreferenceKey.LANGUAGE)?.canRetry==true) }
    test("Recovery retry completion cannot change successor receipt") { val tasks=mutableListOf<Runnable>();val k=PreferenceKey.THEME;lateinit var io:CoalescingPreferenceIo;var calls=0;var accepted=false;io=CoalescingPreferenceIo(java.util.concurrent.Executor{tasks.add(it)},{null},{_,_->calls++;if(calls==2){accepted=io.write(k,"LIGHT"){};true}else false});val o=io.observe{};check(io.write(k,"DARK"){});tasks.removeAt(0).run();check(io.retry(k,checkNotNull(io.receipt(k)),o));tasks.removeAt(0).run();val last=checkNotNull(io.receipt(k));check(accepted&&calls==3&&last.value=="LIGHT"&&last.state==CoalescingPreferenceIo.State.FAILED&&last.canRetry) }

    run {
    val k=PreferenceKey.THEME
    test("Owner replacement emits separate displacement hint") {
        val tasks=mutableListOf<Runnable>();val io=CoalescingPreferenceIo(java.util.concurrent.Executor{tasks.add(it)},{null},{_,_->true});var displaced=0;var changed=0
        val a=io.observe({displaced++},{changed++});val b=io.observe{};check(displaced==1&&changed==0&&!io.isObserving(a)&&io.isObserving(b))
    }
    test("Owner stale selection rejected without queue or receipt") {
        val tasks=mutableListOf<Runnable>();val io=CoalescingPreferenceIo(java.util.concurrent.Executor{tasks.add(it)},{null},{_,_->true});val a=io.observe{};io.observe{}
        check(!io.writeForOwner(k,"DARK",a){}&&io.receipt(k)==null&&tasks.isEmpty())
    }
    test("Owner current selection admitted and confirmed") {
        val tasks=mutableListOf<Runnable>();val io=CoalescingPreferenceIo(java.util.concurrent.Executor{tasks.add(it)},{null},{_,_->true});val a=io.observe{}
        check(io.writeForOwner(k,"DARK",a){});check(io.receiptsForOwner(a)?.get(k)?.state==CoalescingPreferenceIo.State.PENDING);tasks.removeAt(0).run();check(io.receiptsForOwner(a)?.get(k)?.state==CoalescingPreferenceIo.State.COMMIT_CONFIRMED)
    }
    test("Owner stopped token rejects snapshot and selection") {
        val tasks=mutableListOf<Runnable>();val io=CoalescingPreferenceIo(java.util.concurrent.Executor{tasks.add(it)},{null},{_,_->true});val a=io.observe{};io.stopObserving(a)
        check(io.receiptsForOwner(a)==null&&!io.writeForOwner(k,"DARK",a){}&&tasks.isEmpty())
    }
    test("Owner displacement exception does not prevent replacement") {
        val io=CoalescingPreferenceIo(java.util.concurrent.Executor{error("unexpected")},{null},{_,_->true});val a=io.observe({throw IllegalStateException("hint")},{})
        val b=io.observe{};check(!io.isObserving(a)&&io.isObserving(b))
    }
    test("Owner displacement callback outside state lock") {
        val io=CoalescingPreferenceIo(java.util.concurrent.Executor{error("unexpected")},{null},{_,_->true});var unlocked=false
        io.observe({val t=Thread{io.receipts()};t.start();t.join(1000);unlocked=!t.isAlive},{})
        io.observe{};check(unlocked)
    }
    test("Owner replacement preserves admitted operation and retry identity") {
        val tasks=mutableListOf<Runnable>();val io=CoalescingPreferenceIo(java.util.concurrent.Executor{tasks.add(it)},{null},{_,_->false});val a=io.observe{};check(io.writeForOwner(k,"DARK",a){});val b=io.observe{};tasks.removeAt(0).run();val f=checkNotNull(io.receiptsForOwner(b)?.get(k));check(io.receiptsForOwner(a)==null&&!io.retry(k,f,a)&&io.retry(k,f,b));tasks.removeAt(0).run();check(io.receipt(k)?.retried==true)
    }
    test("Owner rejected executor preserves exact earlier receipt") {
        val tasks=mutableListOf<Runnable>();var reject=false;val io=CoalescingPreferenceIo(java.util.concurrent.Executor{if(reject)throw java.util.concurrent.RejectedExecutionException();tasks.add(it)},{null},{_,_->false});val a=io.observe{};check(io.writeForOwner(k,"old",a){});tasks.removeAt(0).run();val prior=io.receipt(k);reject=true;check(!io.writeForOwner(k,"new",a){}&&io.receipt(k)===prior&&tasks.isEmpty())
    }
    }

    run {
    val k=PreferenceKey.THEME
    test("ReadRecovery stale owner rejected before scheduling") {
        val q=mutableListOf<Runnable>();val io=CoalescingPreferenceIo(java.util.concurrent.Executor{q.add(it)},{"DARK"},{_,_->true});val a=io.observe{};io.observe{};check(!io.readForOwner(k,a){}&&q.isEmpty())
    }
    test("ReadRecovery replacement receives latest coalesced read") {
        val q=mutableListOf<Runnable>();var reads=0;var old=0;var fresh:String?=null;val io=CoalescingPreferenceIo(java.util.concurrent.Executor{q.add(it)},{reads++;"DARK"},{_,_->true});val a=io.observe{};check(io.readForOwner(k,a){old++});val b=io.observe{};check(io.readForOwner(k,b){fresh=it.value});check(q.size==1);q.removeAt(0).run();check(reads==1&&old==0&&fresh=="DARK")
    }
    test("ReadRecovery stopped owner pending work skips backend") {
        val q=mutableListOf<Runnable>();var reads=0;var calls=0;val io=CoalescingPreferenceIo(java.util.concurrent.Executor{q.add(it)},{reads++;null},{_,_->true});val a=io.observe{};check(io.readForOwner(k,a){calls++});io.stopObserving(a);q.removeAt(0).run();check(reads==0&&calls==0)
    }
    test("ReadRecovery owner displaced during backend suppresses result") {
        val q=mutableListOf<Runnable>();var calls=0;lateinit var io:CoalescingPreferenceIo;io=CoalescingPreferenceIo(java.util.concurrent.Executor{q.add(it)},{io.observe{};"DARK"},{_,_->true});val a=io.observe{};check(io.readForOwner(k,a){calls++});q.removeAt(0).run();check(calls==0)
    }
    test("ReadRecovery missing and backend failure distinct") {
        val q=mutableListOf<Runnable>();val seen=mutableListOf<CoalescingPreferenceIo.ReadResult>();val io=CoalescingPreferenceIo(java.util.concurrent.Executor{q.add(it)},{if(it==k)throw IllegalStateException() else null},{_,_->true});val a=io.observe{};for(key in PreferenceKey.values())check(io.readForOwner(key,a){seen.add(it)});q.removeAt(0).run();check(seen.size==2&&seen[0].success&&seen[0].value==null&&!seen[1].success)
    }
    test("ReadRecovery newer desired value wins active read") {
        val q=mutableListOf<Runnable>();var admitted=false;var seen:CoalescingPreferenceIo.ReadResult?=null;lateinit var io:CoalescingPreferenceIo;lateinit var a:CoalescingPreferenceIo.Observer;io=CoalescingPreferenceIo(java.util.concurrent.Executor{q.add(it)},{admitted=io.writeForOwner(k,"LIGHT",a){};"DARK"},{_,_->false});a=io.observe{};check(io.readForOwner(k,a){seen=it});q.removeAt(0).run();check(admitted&&seen?.value=="LIGHT"&&seen?.success==true&&io.receipt(k)?.state==CoalescingPreferenceIo.State.FAILED)
    }
    test("ReadRecovery rejection and explicit later read") {
        val q=mutableListOf<Runnable>();var reject=true;var calls=0;val io=CoalescingPreferenceIo(java.util.concurrent.Executor{if(reject)throw java.util.concurrent.RejectedExecutionException();q.add(it)},{"DARK"},{_,_->true});val a=io.observe{};check(!io.readForOwner(k,a){calls++}&&q.isEmpty()&&calls==0);reject=false;check(io.readForOwner(k,a){calls++});q.removeAt(0).run();check(calls==1)
    }
    test("ReadRecovery explicit budget is one retry per key and session") {
        val r=PreferenceReadRecovery();check(r.begin(k,false));check(!r.begin(k,false)&&!r.begin(k,true));r.finish(k,false);check(r.state(k)==PreferenceReadRecovery.State.FAILED&&r.begin(k,true));r.finish(k,false);check(r.state(k)==PreferenceReadRecovery.State.EXHAUSTED&&!r.begin(k,true));check(r.begin(PreferenceKey.LANGUAGE,false));r.finish(PreferenceKey.LANGUAGE,true);check(r.state(PreferenceKey.LANGUAGE)==PreferenceReadRecovery.State.READY);check(PreferenceReadRecovery().begin(k,false))
    }
    }

    run {
    val k=PreferenceKey.THEME
    val l=PreferenceKey.LANGUAGE
    test("Deadline exact boundary and next wake") {
        val r=PreferenceReadRecovery { 100L }; check(r.begin(k,false))
        val before=PreferenceWait.evaluate(r,emptyMap(),5099L); check(before.readDelayed.isEmpty()&&before.nextDelayMs==1L)
        val at=PreferenceWait.evaluate(r,emptyMap(),5100L);check(at.readDelayed==setOf(k)&&at.nextDelayMs==null)
    }
    test("Deadline late read success still accepted") {
        val r=PreferenceReadRecovery { 0L };check(r.begin(k,false));check(PreferenceWait.evaluate(r,emptyMap(),5000L).readDelayed==setOf(k));check(!r.begin(k,true));r.finish(k,true);check(r.state(k)==PreferenceReadRecovery.State.READY&&PreferenceWait.evaluate(r,emptyMap(),9000L).readDelayed.isEmpty())
    }
    test("Deadline late failure keeps explicit retry budget") {
        var now=0L;val r=PreferenceReadRecovery {now};check(r.begin(k,false));now=6000;check(PreferenceWait.evaluate(r,emptyMap(),now).readDelayed==setOf(k));r.finish(k,false);check(r.begin(k,true));check(PreferenceWait.evaluate(r,emptyMap(),now).nextDelayMs==5000L);r.finish(k,false);check(!r.begin(k,true)&&r.state(k)==PreferenceReadRecovery.State.EXHAUSTED)
    }
    test("Deadline read supersede and session isolation") {
        val r=PreferenceReadRecovery {0L};check(r.begin(k,false)&&r.begin(l,false));r.supersede(k);check(PreferenceWait.evaluate(r,emptyMap(),5000L).readDelayed==setOf(l));val fresh=PreferenceReadRecovery {5000L};check(fresh.begin(k,false));check(PreferenceWait.evaluate(fresh,emptyMap(),5000L).nextDelayMs==5000L)
    }
    test("Deadline write age survives owner handoff and late commit") {
        var now=0L;val q=mutableListOf<Runnable>();val io=CoalescingPreferenceIo(java.util.concurrent.Executor{q.add(it)},{null},{_,_->true},{now});val a=io.observe{};check(io.writeForOwner(k,"DARK",a){});now=6000;val b=io.observe{};val pending=io.receiptsForOwner(b)!!;val d=PreferenceWait.evaluate(PreferenceReadRecovery(),pending,now);check(d.writeDelayed==setOf(k)&&d.nextDelayMs==null&&!pending.getValue(k).canRetry);q.removeAt(0).run();check(io.receipt(k)?.state==CoalescingPreferenceIo.State.COMMIT_CONFIRMED&&PreferenceWait.evaluate(PreferenceReadRecovery(),io.receipts(),now).writeDelayed.isEmpty())
    }
    test("Deadline replacement and rejection preserve proper age") {
        var now=0L;var reject=false;val q=mutableListOf<Runnable>();val io=CoalescingPreferenceIo(java.util.concurrent.Executor{if(reject)throw java.util.concurrent.RejectedExecutionException();q.add(it)},{null},{_,_->false},{now});val a=io.observe{};check(io.writeForOwner(k,"old",a){});now=6000;check(io.writeForOwner(k,"new",a){});check(PreferenceWait.evaluate(PreferenceReadRecovery(),io.receipts(),now).nextDelayMs==5000L);q.removeAt(0).run();val old=io.receipt(k);reject=true;check(!io.writeForOwner(k,"rejected",a){}&&io.receipt(k)===old)
    }
    test("Deadline next wake selects earliest pending key") {
        var now=0L;val r=PreferenceReadRecovery{now};check(r.begin(k,false));now=1000;check(r.begin(l,false));val w=PreferenceWait.evaluate(r,emptyMap(),4999L);check(w.nextDelayMs==1L);val at=PreferenceWait.evaluate(r,emptyMap(),5000L);check(at.readDelayed==setOf(k)&&at.nextDelayMs==1000L);check(PreferenceWait.evaluate(r,emptyMap(),6000L).nextDelayMs==null)
    }
    test("Deadline late failure enables only genuine write retry") {
        var now=0L;val q=mutableListOf<Runnable>();val io=CoalescingPreferenceIo(java.util.concurrent.Executor{q.add(it)},{null},{_,_->false},{now});val a=io.observe{};check(io.writeForOwner(k,"DARK",a){});now=5000;val p=io.receipt(k)!!;check(!io.retry(k,p,a));q.removeAt(0).run();val failed=io.receipt(k)!!;check(failed.canRetry&&io.retry(k,failed,a));check(PreferenceWait.evaluate(PreferenceReadRecovery(),io.receipts(),now).nextDelayMs==5000L);q.removeAt(0).run();check(!io.receipt(k)!!.canRetry)
    }
    }

    run {
    val k=PreferenceKey.THEME
    val l=PreferenceKey.LANGUAGE
    test("Reclaim explicit handoff rotates token and displaces current") {
        val q=mutableListOf<Runnable>();var hints=0;val io=CoalescingPreferenceIo(java.util.concurrent.Executor{q.add(it)},{null},{_,_->true});val a=io.observe{};val b=io.observe({hints++}){};val fresh=io.reacquire(a)!!;check(fresh!==a&&hints==1&&io.isObserving(fresh)&&!io.isObserving(b));check(io.reacquire(a)==null&&io.reacquire(fresh)==null)
    }
    test("Reclaim retired displaced token cannot reclaim") {
        val io=CoalescingPreferenceIo(java.util.concurrent.Executor{}, {null},{_,_->true});val a=io.observe{};val b=io.observe{};io.stopObserving(a);check(io.reacquire(a)==null&&io.isObserving(b));io.stopObserving(b);check(io.reacquire(b)==null)
    }
    test("Reclaim foreign token rejected and cannot be retired by another coordinator") {
        val a=CoalescingPreferenceIo(java.util.concurrent.Executor{}, {null},{_,_->true});val b=CoalescingPreferenceIo(java.util.concurrent.Executor{}, {null},{_,_->true});val x=a.observe{};val y=b.observe{};check(b.reacquire(x)==null);b.stopObserving(x);a.observe{};check(a.reacquire(x)!=null&&b.isObserving(y))
    }
    test("Reclaim vacant slot and stale stop preserve successor") {
        val io=CoalescingPreferenceIo(java.util.concurrent.Executor{}, {null},{_,_->true});val a=io.observe{};val b=io.observe{};io.stopObserving(b);val fresh=io.reacquire(a)!!;io.stopObserving(a);check(io.isObserving(fresh)&&io.receiptsForOwner(a)==null)
    }
    test("Reclaim stale reads writes and retries rejected after reacquisition") {
        val q=mutableListOf<Runnable>();val io=CoalescingPreferenceIo(java.util.concurrent.Executor{q.add(it)},{null},{_,_->false});val a=io.observe{};check(io.writeForOwner(k,"DARK",a){});q.removeAt(0).run();val failed=io.receipt(k)!!;io.observe{};val fresh=io.reacquire(a)!!;check(!io.readForOwner(k,a){}&&!io.writeForOwner(k,"LIGHT",a){}&&!io.retry(k,failed,a));check(io.retry(k,failed,fresh));q.removeAt(0).run();check(!io.receipt(k)!!.canRetry)
    }
    test("Reclaim admitted work and age preserved with fresh read") {
        val q=mutableListOf<Runnable>();var now=1L;var old=0;var latest:String?=null;val io=CoalescingPreferenceIo(java.util.concurrent.Executor{q.add(it)},{null},{_,_->true},{now});val a=io.observe{};check(io.writeForOwner(k,"DARK",a){}&&io.readForOwner(k,a){old++});val p=io.receipt(k)!!;io.observe{};now=6000;val fresh=io.reacquire(a)!!;check(io.receipt(k)===p&&PreferenceWait.evaluate(PreferenceReadRecovery(),io.receipts(),now).writeDelayed==setOf(k));check(io.readForOwner(k,fresh){latest=it.value});check(q.size==1);q.removeAt(0).run();check(old==0&&latest=="DARK"&&io.receipt(k)?.state==CoalescingPreferenceIo.State.COMMIT_CONFIRMED)
    }
    test("Reclaim repeated explicit handoffs retain one drain and bounded pending keys") {
        val q=mutableListOf<Runnable>();var reads=0;var commits=0;val io=CoalescingPreferenceIo(java.util.concurrent.Executor{q.add(it)},{reads++;null},{_,_->commits++;true});var a=io.observe{};var b=io.observe{};repeat(100){a=io.reacquire(a)!!;check(io.readForOwner(k,a){}&&io.writeForOwner(k,"DARK",a){});b=io.reacquire(b)!!;check(io.readForOwner(l,b){}&&io.writeForOwner(l,"TR",b){})};check(q.size==1);q.removeAt(0).run();check(reads==0&&commits==2&&io.isObserving(b))
    }
    test("Reclaim recovery preserves failed and spent retry budget") {
        val r=PreferenceReadRecovery{1L};check(r.begin(k,false)&&r.begin(l,false));r.finish(k,false);check(r.begin(k,true));r.finish(l,false);r.prepareReacquisition();check(r.state(k)==PreferenceReadRecovery.State.EXHAUSTED&&r.pendingSince(k)==null&&!r.begin(k,true));check(r.state(l)==PreferenceReadRecovery.State.FAILED&&r.begin(l,true));r.finish(l,true);r.prepareReacquisition();check(r.begin(l,false));r.finish(l,false);check(r.state(l)==PreferenceReadRecovery.State.EXHAUSTED&&!r.begin(l,true))
    }
    }

    test("Provenance valid local storage result") {
        check(PreferenceValueSource.fromRead("DARK",true,true)==PreferenceValueSource.STORAGE_VALUE)
    }
    test("Provenance missing is default not failure") {
        check(PreferenceValueSource.fromRead(null,true,false)==PreferenceValueSource.MISSING_DEFAULT)
    }
    test("Provenance invalid stored value is default") {
        check(PreferenceValueSource.fromRead("dark",true,false)==PreferenceValueSource.INVALID_DEFAULT)
    }
    test("Provenance failure never verifies even nonnull value") {
        check(PreferenceValueSource.fromRead("DARK",false,true)==PreferenceValueSource.UNCONFIRMED)
        check(PreferenceValueSource.fromRead(null,false,false)==PreferenceValueSource.UNCONFIRMED)
    }
    test("Provenance process selection wins independently of read status") {
        for(ready in listOf(false,true)) for(origin in PreferenceValueSource.values())
            check(PreferenceValueSource.visible(true,true,ready,origin)==PreferenceValueSource.PROCESS_SELECTION)
    }
    test("Provenance inactive window dominates all sources") {
        for(desired in listOf(false,true)) for(ready in listOf(false,true)) for(origin in PreferenceValueSource.values())
            check(PreferenceValueSource.visible(false,desired,ready,origin)==PreferenceValueSource.STALE)
    }
    test("Provenance pending or failed read never verifies retained value") {
        for(origin in PreferenceValueSource.values())
            check(PreferenceValueSource.visible(true,false,false,origin)==PreferenceValueSource.UNCONFIRMED)
    }
    test("Provenance ready requires current observation") {
        check(PreferenceValueSource.visible(true,false,true,null)==PreferenceValueSource.UNCONFIRMED)
        for(origin in listOf(PreferenceValueSource.STORAGE_VALUE,PreferenceValueSource.MISSING_DEFAULT,PreferenceValueSource.INVALID_DEFAULT))
            check(PreferenceValueSource.visible(true,false,true,origin)==origin)
        check(PreferenceValueSource.visible(true,false,true,PreferenceValueSource.STALE)==PreferenceValueSource.UNCONFIRMED)
    }

    run {
    fun frame(active:Boolean=true, shown:String="TR", desired:String?=null, ready:Boolean=false, origin:PreferenceValueSource?=null)=PreferenceFrame.resolve(active,shown,desired,ready,origin)
    test("Frame first frame has no verified selection") { val f=frame(false);check(f.source==PreferenceValueSource.STALE&&!f.showSelected&&!f.statusCurrent) }
    test("Frame pending or failed read remains provisional") { for(o in PreferenceValueSource.values()){val f=frame(origin=o);check(f.source==PreferenceValueSource.UNCONFIRMED&&!f.showSelected&&f.statusCurrent)} }
    test("Frame ready storage observation selects current value") { val f=frame(ready=true,origin=PreferenceValueSource.STORAGE_VALUE);check(f.source==PreferenceValueSource.STORAGE_VALUE&&f.showSelected) }
    test("Frame ready missing and invalid defaults are explicit") { for(o in listOf(PreferenceValueSource.MISSING_DEFAULT,PreferenceValueSource.INVALID_DEFAULT)){val f=frame(ready=true,origin=o);check(f.source==o&&f.showSelected)} }
    test("Frame matching admitted selection takes precedence") { for(ready in listOf(false,true))for(o in PreferenceValueSource.values()){val f=frame(desired="TR",ready=ready,origin=o);check(f.source==PreferenceValueSource.PROCESS_SELECTION&&f.showSelected)} }
    test("Frame mismatched receipt cannot confirm rendered value") { for(o in PreferenceValueSource.values()){val f=frame(desired="EN",ready=true,origin=o);check(f.source==PreferenceValueSource.UNCONFIRMED&&!f.showSelected)} }
    test("Frame inactive window never presents current selection or status") { for(d in listOf(null,"TR","EN"))for(o in PreferenceValueSource.values()){val f=frame(false,desired=d,ready=true,origin=o);check(f.source==PreferenceValueSource.STALE&&!f.showSelected&&!f.statusCurrent)} }
    test("Frame language and theme resolve independently") { val language=frame(ready=true,origin=PreferenceValueSource.STORAGE_VALUE);val theme=frame(shown="AMOLED");check(language.showSelected&&!theme.showSelected);check(frame(shown="AMOLED",desired="AMOLED").showSelected);check(!frame(ready=true).showSelected) }
    }

    run {
    val l=PreferenceKey.LANGUAGE; val t=PreferenceKey.THEME
    val owner=Any(); val receipt=Any()
    fun capture(active:Boolean=true, token:Any?=owner, language:String="TR", theme:String="AMOLED",
        receipts:Map<PreferenceKey,Any> = mapOf(l to receipt), reads:Map<PreferenceKey,String> = mapOf(t to "PENDING"),
        origins:Map<PreferenceKey,PreferenceValueSource> = emptyMap(), rd:Set<PreferenceKey> = setOf(t), wd:Set<PreferenceKey> = emptySet()) =
        PreferenceUiSnapshot.capture(language,theme,token,active,receipts,reads,origins,rd,wd)
    test("Snapshot initial inactive frame has no owner authority") { val s=capture(false,null,receipts=emptyMap(),reads=emptyMap(),rd=emptySet());check(!s.actionsEnabled&&s.owner==null&&s.language=="TR"&&s.theme=="AMOLED"&&s.receipts.isEmpty()) }
    test("Snapshot absent owner cannot enable actions") { check(!capture(token=null).actionsEnabled) }
    test("Snapshot active frame preserves exact rendered identities") { val s=capture();check(s.actionsEnabled&&s.owner===owner&&s.receipts[l]===receipt) }
    test("Snapshot handoff leaves previously published frame unchanged") { val a=capture();val fresh=Any();val b=capture(token=fresh,language="EN");check(a.owner===owner&&a.language=="TR"&&b.owner===fresh&&b.language=="EN") }
    test("Snapshot detached maps survive producer mutation") { val r=mutableMapOf(l to receipt);val reads=mutableMapOf(t to "PENDING");val origins=mutableMapOf(l to PreferenceValueSource.STORAGE_VALUE);val s=capture(receipts=r,reads=reads,origins=origins);r.clear();reads.clear();origins.clear();check(s.receipts[l]===receipt&&s.readStates[t]=="PENDING"&&s.readOrigins[l]==PreferenceValueSource.STORAGE_VALUE) }
    test("Snapshot detached delay sets survive producer mutation") { val rd=mutableSetOf(t);val wd=mutableSetOf(l);val s=capture(rd=rd,wd=wd);rd.clear();wd.clear();check(s.readDelayed==setOf(t)&&s.writeDelayed==setOf(l)) }
    test("Snapshot published collections reject mutation") { val s=capture();check(runCatching{(s.receipts as MutableMap).clear()}.isFailure);check(runCatching{(s.readDelayed as MutableSet).clear()}.isFailure) }
    test("Snapshot inactive frame preserves last observed values without authority") { val s=capture(false,language="EN",theme="DARK",wd=setOf(l));check(!s.actionsEnabled&&s.owner===owner&&s.language=="EN"&&s.theme=="DARK"&&s.receipts[l]===receipt&&s.writeDelayed==setOf(l)) }
    }

    run {
    data class Token(val id:Int)
    val l=PreferenceKey.LANGUAGE; val t=PreferenceKey.THEME
    val owner=Token(1); val receipt=Token(2)
    fun frame(lang:String="TR", theme:String="AMOLED", token:Token?=owner, active:Boolean=true,
        receipts:Map<PreferenceKey,Token> = mapOf(l to receipt), reads:Map<PreferenceKey,String> = mapOf(l to "READY"),
        origins:Map<PreferenceKey,PreferenceValueSource> = mapOf(l to PreferenceValueSource.STORAGE_VALUE),
        rd:Set<PreferenceKey> = emptySet(), wd:Set<PreferenceKey> = emptySet()) =
        PreferenceUiSnapshot.capture(lang,theme,token,active,receipts,reads,origins,rd,wd)
    test("Publication equivalent frame retains instance") { val a=frame();check(a.retainOrReplace(frame())===a) }
    test("Publication equal-valued distinct owner must replace") { val a=frame();val b=frame(token=Token(1));check(a.retainOrReplace(b)===b) }
    test("Publication equal-valued distinct receipt must replace") { val a=frame();val b=frame(receipts=mapOf(l to Token(2)));check(a.retainOrReplace(b)===b) }
    test("Publication owner loss and reacquisition remain visible") { val a=frame();val b=frame(active=false);val c=frame(token=Token(1));check(a.retainOrReplace(b)===b&&!b.actionsEnabled);check(b.retainOrReplace(c)===c&&c.actionsEnabled) }
    test("Publication language and theme differences replace") { val a=frame();val b=frame(lang="EN");val c=frame(theme="LIGHT");check(a.retainOrReplace(b)===b&&a.retainOrReplace(c)===c) }
    test("Publication read state and provenance differences replace") { val a=frame();val b=frame(reads=mapOf(l to "FAILED"));val c=frame(origins=mapOf(l to PreferenceValueSource.UNCONFIRMED));check(a.retainOrReplace(b)===b&&a.retainOrReplace(c)===c) }
    test("Publication delay changes and receipt key changes replace") { val a=frame();val b=frame(rd=setOf(l));val c=frame(wd=setOf(t));val d=frame(receipts=mapOf(t to receipt));val e=frame(receipts=emptyMap());check(listOf(b,c,d,e).all{a.retainOrReplace(it)===it}) }
    test("Publication repeated current hints retain latest inactive frame") { val a=frame(active=false);var current=a;repeat(100){current=current.retainOrReplace(frame(active=false))};check(current===a&&!current.actionsEnabled) }
    }
    println("TOTAL $count PASS; JVM ONLY")
}
