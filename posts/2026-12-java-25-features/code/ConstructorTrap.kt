open class Shape {
    init {
        println("Shape() sees: " + describe())
    }

    open fun describe(): String = "a shape"
}

class Circle(private val radius: Double) : Shape() {
    override fun describe() = "a circle of radius $radius"
}

class Label(private val text: String) : Shape() {
    override fun describe() = "a label of ${text.length} chars"
}

fun main() {
    Circle(2.0)
    try {
        Label("hello")
    } catch (e: NullPointerException) {
        println("Label: NullPointerException, text is still null")
    }
}
