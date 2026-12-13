// Independent acceptance tests. The model never receives this file.
import kotlin.random.Random

fun main(args: Array<String>) {
    val task = args.single()
    val random = Random(20261213)
    var checks = 0
    var failures = 0
    fun verify(a: Int, b: Int, expected: Long) {
        checks++
        val actual = calc(a,b)
        if (actual != expected) {
            failures++
            if (failures <= 8) println("Mismatch: a=$a b=$b actual=$actual expected=$expected")
        }
    }
    val boundaries = listOf(Int.MIN_VALUE,-100,-1,0,1,2,7,60,1250,Int.MAX_VALUE)
    val pairs = boundaries.flatMap { a -> boundaries.map { b -> a to b } } +
        List(400) { random.nextInt(-10000,100001) to random.nextInt(-10000,100001) }
    for ((a,b) in pairs) {
        val expected = when (task) {
            "mass" -> maxOf(a,0).toLong() * maxOf(b,0).toLong()
            "remaining" -> maxOf(0L,maxOf(a,0).toLong()-maxOf(b,0).toLong())
            "duration" -> if (b <= 0) -1L else {
                val d=maxOf(a,0).toLong()
                d / b + if (d % b == 0L) 0L else 1L
            }
            else -> error("Unknown task")
        }
        verify(a,b,expected)
    }
    println("CHECKS=$checks FAILURES=$failures")
    if (failures != 0) kotlin.system.exitProcess(1)
}
