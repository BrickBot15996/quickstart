package brickbot.quickstart.controlalgorithms

import com.qualcomm.robotcore.util.ElapsedTime
import com.qualcomm.robotcore.util.Range
import kotlin.math.abs
import kotlin.math.sign

class PDFSController(
    var kP: Double,
    var kD: Double,
    var minKF: Double,
    var maxKF: Double,
    var kStatic: Double
) {
    var feedforwardMultiplier = 1.0
        private set
    // Position range used to interpolate the feedforward between minKF and maxKF.
    // NaN until setLimits() is called; without limits the feedforward is minKF.
    var minPosition = Double.NaN
        private set
    var maxPosition = Double.NaN
        private set
    var errorThreshold = 50.0
        private set

    // NaN until the first compute() call, so the first velocity is 0 instead of a spike.
    private var lastPosition = Double.NaN
    private var target = 0.0
    private val timer: ElapsedTime = ElapsedTime()

    constructor(kP: Double, kD: Double, kF: Double, kStatic: Double): this(kP, kD, kF, kF, kStatic)
    constructor(pdfsConstants: PDFSConstants) : this(pdfsConstants.kP, pdfsConstants.kD, pdfsConstants.minKF, pdfsConstants.maxKF, pdfsConstants.kStatic)

    fun setConstants(kP: Double, kD: Double, minKF: Double, maxKF: Double, kStatic: Double): PDFSController {
        this.kP = kP
        this.kD = kD
        this.minKF = minKF
        this.maxKF = maxKF
        this.kStatic = kStatic

        return this
    }

    fun setConstants(kP: Double, kD: Double, kF: Double, kStatic: Double): PDFSController {
        return setConstants(kP, kD, kF, kF, kStatic)
    }

    fun setConstants(pdfsConstants: PDFSConstants): PDFSController {
        return setConstants(pdfsConstants.kP, pdfsConstants.kD, pdfsConstants.minKF, pdfsConstants.maxKF, pdfsConstants.kStatic)
    }

    /**
     * Sets a single (position-independent) kF. Throws if this controller uses an interpolated
     * feedforward (minKF != maxKF); use setConstants() to change those.
     */
    fun setKF(kF: Double): PDFSController {
        if (minKF != maxKF) {
            throw IllegalArgumentException("You tried to set a singular kF to a PDFSController with a min and max kF.")
        }
        minKF = kF
        maxKF = kF

        return this
    }

    fun setTarget(target: Double): PDFSController {
        this.target = target

        return this
    }

    fun setErrorThreshold(errorThreshold: Double): PDFSController {
        this.errorThreshold = errorThreshold

        return this
    }

    /**
     * Sets the position range for the feedforward interpolation: minKF is applied at minPosition,
     * maxKF at maxPosition, linearly in between and clamped outside. It does NOT clamp the target
     * or the output.
     */
    fun setLimits(minPosition: Double, maxPosition: Double): PDFSController {
        if (!(minPosition < maxPosition)) {
            throw IllegalArgumentException("minPosition ($minPosition) must be smaller than maxPosition ($maxPosition).")
        }
        this.minPosition = minPosition
        this.maxPosition = maxPosition

        return this
    }

    fun compute(currentPosition: Double, targetPosition: Double): Double {
        target = targetPosition
        return compute(currentPosition)
    }

    fun compute(currentPosition: Double): Double {
        val error = target - currentPosition

        // Time since the previous compute() call, then restart the timer for the next one.
        val dt = timer.seconds()
        timer.reset()

        // Derivative on measurement: velocity of the mechanism (position units per second).
        val currentVelocity = if (lastPosition.isNaN() || dt <= 0.0) 0.0
                              else (currentPosition - lastPosition) / dt
        lastPosition = currentPosition

        val feedforwardPower = feedforwardMultiplier * getKF(currentPosition)
        val staticPower = if (abs(error) < errorThreshold) sign(error) * kStatic else 0.0

        return kP * error - kD * currentVelocity + staticPower + feedforwardPower
    }

    /**
     * @return the kF at the given position: minKF if no limits are set or minKF == maxKF,
     * otherwise linearly interpolated between minKF (at minPosition) and maxKF (at maxPosition),
     * clamped to that range.
     */
    fun getKF(position: Double): Double {
        if (minKF == maxKF || minPosition.isNaN() || maxPosition.isNaN()) {
            return minKF
        }
        val ratio = Range.clip((position - minPosition) / (maxPosition - minPosition), 0.0, 1.0)
        return minKF + (maxKF - minKF) * ratio
    }

    /**
     * @param multiplier value between -1 and 1
     * Example: consider a pivoting arm, you would want the feedforward
     * to scale sinusoidally with the arm's angle from the ground:
     * for the pivot motor:
        ```
            update(){
                //...
                controller.setFeedforwardMultiplier(sin(angle));
                power = controller.compute(motor.getCurrentPosition());
                //...
            }
        ```
     */
    fun setFeedforwardMultiplier(multiplier: Double): PDFSController {
        feedforwardMultiplier = Range.clip(multiplier, -1.0, 1.0)

        return this
    }
}