package tw.rearguard.app
fun main(){
 check(Reading(10f,36f).ttc==1f)
 check(Reading(10f,0f).ttc.isInfinite())
 check(Reading(10f,-5f).ttc.isInfinite())
 check(Reading(0f,0f).risk(3f)=="碰撞")
 check(Reading(1f,0f).risk(3f)=="注意")
 check(Reading(10f,36f).risk(3f)=="危險")
 check(Reading(20f,36f).risk(3f)=="注意")
 check(Reading(40f,36f).risk(3f)=="低風險")
 check(simulate(Scenario.CRUISE,5f).distance==18f)
 check(simulate(Scenario.APPROACH,6f).distance==0f)
 check(simulate(Scenario.BRAKE,2f).speed==0f)
 check(simulate(Scenario.BRAKE,3f).distance==13f)
 check(simulate(Scenario.AWAY,2f).distance==12f)
 check(runCatching{Reading(Float.NaN,0f)}.isFailure)
 check(runCatching{simulate(Scenario.AWAY,-1f)}.isFailure)
 println("15 checks passed")
}