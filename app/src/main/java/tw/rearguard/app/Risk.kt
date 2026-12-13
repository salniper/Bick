package tw.rearguard.app

data class Reading(val distance: Float, val speed: Float) {
 init { require(distance.isFinite() && distance >= 0 && speed.isFinite()) }
 val ttc: Float get() = if(distance == 0f) 0f else if(speed > 0) distance / (speed / 3.6f) else Float.POSITIVE_INFINITY
 fun risk(warn: Float): String = when { distance <= 0f -> "碰撞"; ttc <= warn/2 -> "危險"; ttc <= warn || distance <= 2f -> "注意"; else -> "低風險" }
}
enum class Scenario(val label:String) { CRUISE("正常行駛"), APPROACH("快速接近"), BRAKE("突然煞車"), AWAY("後車遠離") }
fun simulate(s:Scenario,t:Float):Reading {
 require(t.isFinite() && t>=0)
 return when(s) {
 Scenario.CRUISE -> Reading(18f,0f)
 Scenario.APPROACH -> Reading((30f-5f*t).coerceAtLeast(0f),18f)
 Scenario.BRAKE -> { val u=(t-2f).coerceAtLeast(0f); Reading((15f-2f*u*u).coerceAtLeast(0f),14.4f*u) }
 Scenario.AWAY -> Reading(8f+2f*t,-7.2f)
 }
}