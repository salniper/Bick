package tw.rearguard.app
import android.os.Bundle
import android.media.ToneGenerator
import android.media.AudioManager
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Locale
import java.text.SimpleDateFormat
import java.util.Date

class MainActivity: ComponentActivity() {
 private val prefs by lazy { getSharedPreferences("rear", MODE_PRIVATE) }
 private var tone:ToneGenerator?=null
 private var pending=""
 private var foreground by mutableStateOf(false)
 override fun onStart(){super.onStart();foreground=true}
 private var exportStatus by mutableStateOf("")
 private val export=registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")){ uri ->
  if(uri!=null) exportStatus=runCatching { contentResolver.openOutputStream(uri)?.use { it.write(pending.toByteArray(Charsets.UTF_8)) } ?: error("無法開啟檔案"); "匯出完成" }.getOrElse { "匯出失敗" }
 }
 override fun onStop(){ foreground=false; super.onStop(); tone?.stopTone(); getSystemService(VibratorManager::class.java).defaultVibrator.cancel() }
 override fun onSaveInstanceState(outState:Bundle){outState.putString("export",pending);super.onSaveInstanceState(outState)}
 override fun onDestroy(){tone?.release(); super.onDestroy()}
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);pending=savedInstanceState?.getString("export") ?: "";setContent{MaterialTheme(colorScheme=darkColorScheme(primary=Color(0xff64d9b1),background=Color(0xff101820))){Screen()}}}
 @Composable private fun Screen(){
 var page by rememberSaveable { mutableIntStateOf(0) }; var scenario by remember { mutableStateOf(Scenario.CRUISE) }
 var tick by remember { mutableIntStateOf(0) }; var running by remember { mutableStateOf(false) }
 var warn by remember { mutableFloatStateOf(prefs.getFloat("warn",3f).coerceIn(1f,6f)) }
 var sound by remember { mutableStateOf(prefs.getBoolean("sound",true)) }; var vibration by remember { mutableStateOf(prefs.getBoolean("vibrate",true)) }
 var log by remember { mutableStateOf(prefs.getString("log", "") ?: "") }; var confirm by remember { mutableStateOf(false) }
 val history=remember { mutableStateListOf<Reading>() }; val reading=simulate(scenario,tick/10f); val risk=reading.risk(warn)
 val color=when(risk){"碰撞","危險"->Color(0xffff6b6b);"注意"->Color(0xffffc857);else->Color(0xff64d9b1)}
 LaunchedEffect(running,scenario,foreground){ if(!foreground) running=false; while(running && foreground){ delay(100); tick++; history.add(simulate(scenario,tick/10f)); if(history.size>200) history.removeAt(0); if(tick>=200 || simulate(scenario,tick/10f).distance==0f) running=false } }
 LaunchedEffect(risk,scenario){ if(risk!="低風險" && tick>0 && foreground){ val line="${System.currentTimeMillis()},SIM,${reading.distance},${reading.speed},${if(reading.ttc.isFinite()) reading.ttc else ""},$risk"; log=(line+"\n"+log).lineSequence().filter{it.isNotBlank()}.take(500).joinToString("\n");prefs.edit().putString("log",log).apply(); if(lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)){if(sound) runCatching{ if(tone==null) tone=ToneGenerator(AudioManager.STREAM_MUSIC,60);tone?.startTone(ToneGenerator.TONE_PROP_BEEP,250)};if(vibration) runCatching { getSystemService(VibratorManager::class.java).defaultVibrator.vibrate(VibrationEffect.createOneShot(200,VibrationEffect.DEFAULT_AMPLITUDE)) }} } }
 Scaffold(bottomBar={NavigationBar{listOf("監測","分析","紀錄","設定").forEachIndexed{i,s->NavigationBarItem(selected=page==i,onClick={page=i},icon={Text(listOf("◎","∿","≡","⚙")[i])},label={Text(s)})}}}){pad->Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
 Text("RearGuard",fontSize=30.sp); Text("模擬模式 · 非道路安全設備",color=Color(0xffffc857))
 when(page){0->{
 Text(risk,color=color,fontSize=32.sp)
 Canvas(Modifier.fillMaxWidth().height(220.dp)){val c=Offset(size.width/2,size.height*.18f);val r=minOf(size.width*.45f,size.height*.78f);for(i in 1..4)drawArc(Color(0xff34534e),0f,180f,false,topLeft=Offset(c.x-r*i/4,c.y-r*i/4),size=androidx.compose.ui.geometry.Size(r*i/2,r*i/2),style=Stroke(2f));drawLine(Color.Gray,c,Offset(c.x,c.y+r),strokeWidth=2f);drawCircle(Color.White,10f,c);drawCircle(color,12f,Offset(c.x,c.y+r*(reading.distance/50f).coerceIn(0f,1f)))}
 Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Card(Modifier.weight(1f)){Column(Modifier.padding(12.dp)){Text("後車距離");Text("${fmt(reading.distance)} m",fontSize=24.sp)}};Card(Modifier.weight(1f)){Column(Modifier.padding(12.dp)){Text(if(reading.speed<0) "遠離速度" else "接近速度");Text("${fmt(kotlin.math.abs(reading.speed))} km/h",fontSize=22.sp)}}};Text("預估碰撞時間 ${if(reading.ttc.isFinite()) fmt(reading.ttc)+" 秒" else "—"}",fontSize=22.sp)
 Text("選擇模擬情境");Scenario.entries.chunked(2).forEach{pair->Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){pair.forEach{s->FilterChip(selected=scenario==s,onClick={running=false;scenario=s;tick=0;history.clear()},label={Text(s.label)})}}}
 Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Button(onClick={if(tick>=200 || reading.distance==0f){tick=0;history.clear()};running=!running}){Text(if(running)"暫停" else "開始模擬")};OutlinedButton(onClick={running=false;tick=0;history.clear()}){Text("重設")}}
 Text("模擬時間 ${fmt(tick/10f)} 秒 · ${if(running) "執行中" else if(reading.distance==0f || tick>=200) "情境結束" else "已暫停"}");LinearProgressIndicator(progress={ (tick/200f).coerceIn(0f,1f) },modifier=Modifier.fillMaxWidth());Text("雷達圖為示意，非實際量測；TTC 假設相對速度不變。",style=MaterialTheme.typography.bodySmall)
 };1->{Text("距離變化（公尺）",fontSize=22.sp);Plot(history.map{it.distance},50f,Color(0xff64d9b1));Text("接近速度（km/h）");Plot(history.map{it.speed},60f,Color(0xffffc857));Text("最近 ${history.size} 筆模擬取樣，每 0.1 秒一筆")};2->{Text("警示事件",fontSize=22.sp);Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){Button(onClick={pending="epoch_ms,source,distance_m,closing_kmh,ttc_s,risk\n"+log;export.launch("RearGuard-events.csv")}){Text("匯出 CSV")};OutlinedButton(onClick={confirm=true}){Text("清除")}};Text(exportStatus);if(log.isBlank())Text("尚無事件");log.lineSequence().filter{it.isNotBlank()}.take(100).forEach{line->val p=line.split(',');if(p.size==6){Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp)){Text(p[5]);Text("${p[2]} m · ${p[3]} km/h");Text(p[0].toLongOrNull()?.let{SimpleDateFormat("MM/dd HH:mm:ss",Locale.TAIWAN).format(Date(it))}?:"未知時間")}}}}};3->{Text("警示時間門檻 ${fmt(warn)} 秒");Slider(warn,{warn=it;prefs.edit().putFloat("warn",it).apply()},valueRange=1f..6f);Row{Text("聲音",Modifier.weight(1f));Switch(sound,{sound=it;prefs.edit().putBoolean("sound",it).apply()})};Row{Text("震動",Modifier.weight(1f));Switch(vibration,{vibration=it;prefs.edit().putBoolean("vibrate",it).apply()})};Text("門檻僅供模擬。硬體整合暫停。")}}
 }}
 if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("清除所有事件？")},confirmButton={TextButton(onClick={log="";prefs.edit().remove("log").apply();confirm=false}){Text("清除")}},dismissButton={TextButton(onClick={confirm=false}){Text("取消")}})
 }
 private fun fmt(x:Float)=String.format(Locale.US,"%.1f",x)
 @Composable private fun Plot(values:List<Float>,max:Float,color:Color){Canvas(Modifier.fillMaxWidth().height(130.dp)){val zero=size.height*.75f;drawLine(Color.Gray,Offset(0f,zero),Offset(size.width,zero));values.zipWithNext().forEachIndexed{i,(a,b)->val dx=size.width/(values.size-1);val y:(Float)->Float={v->zero-(v/max).coerceIn(-.3f,1f)*zero};drawLine(color,Offset(i*dx,y(a)),Offset((i+1)*dx,y(b)),strokeWidth=3f)}}}
}
