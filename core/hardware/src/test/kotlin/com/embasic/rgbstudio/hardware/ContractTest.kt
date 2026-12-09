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
    println("TOTAL $count PASS; JVM ONLY")
}
