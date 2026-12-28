package brickbot.quickstart.commandbase

import com.qualcomm.robotcore.util.ElapsedTime
import java.util.function.BooleanSupplier

class TimedCommand @JvmOverloads constructor(
    commandName: String = "",
    private val function: BooleanSupplier,
    private val timeoutSeconds: Double
): Command(commandName) {
    private val timeoutMs: Long = (timeoutSeconds * 1000).toLong()
    private lateinit var timer: ElapsedTime

    @JvmOverloads
    constructor(commandName: String = "", function: Runnable, timeoutSeconds: Double): this(
        commandName,
        BooleanSupplier {
            function.run()
            false
        },
        timeoutSeconds
    )

    override fun run(): Boolean {
        if (!::timer.isInitialized) {
            timer = ElapsedTime()
            timer.reset()
        }

        return function.asBoolean || (timer.milliseconds() > timeoutMs)
    }

    override fun clone(): Command {
        return TimedCommand(commandName, function, timeoutSeconds)
    }
}