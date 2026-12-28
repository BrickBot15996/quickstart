package brickbot.quickstart.subsystems

import com.qualcomm.robotcore.hardware.HardwareMap

abstract class Subsystem {
    init {
        SubsystemManager.add(this)
    }

    private var readIntervalMs = 0
    private var computeIntervalMs = 0
    private var writeIntervalMs = 0
    private var lastReadTimestamp = 0
    private var lastComputeTimestamp = 0
    private var lastWriteTimestamp = 0

    abstract fun init(hwMap: HardwareMap)
    abstract fun read()
    abstract fun compute()
    abstract fun write()

    fun setReadIntervalMs(readIntervalMs: Int): Subsystem {
        this.readIntervalMs = readIntervalMs
        return this
    }

    fun setComputeIntervalMs(computeIntervalMs: Int): Subsystem {
        this.computeIntervalMs = computeIntervalMs
        return this
    }

    fun setWriteIntervalMs(writeIntervalMs: Int): Subsystem {
        this.writeIntervalMs = writeIntervalMs
        return this
    }

    /**
     * This method is used by the SubsystemManager, do not use it.
     */
    internal fun update(timestamp: Int) {
        if (timestamp - lastReadTimestamp >= readIntervalMs) {
            read()
            lastReadTimestamp = timestamp
        }
        if (timestamp - lastComputeTimestamp >= computeIntervalMs) {
            compute()
            lastComputeTimestamp = timestamp
        }
        if (timestamp - lastWriteTimestamp >= writeIntervalMs) {
            write()
            lastWriteTimestamp = timestamp
        }
    }
}