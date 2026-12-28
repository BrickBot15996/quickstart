package brickbot.quickstart.controlalgorithms

import com.qualcomm.robotcore.util.ElapsedTime
import com.qualcomm.robotcore.util.Range
import kotlin.math.abs
import kotlin.math.sign

/**
 * Position controller: P + D (on measurement) + feedforward + static friction.
 *
 * output = kP·error − kD·velocity + sign(error)·kStatic (only when |error| < errorThreshold)
 *          + feedforwardMultiplier·getKF(current)
 *
 * error = target − current. velocity = (current − last) / dt, in position units per second,
 * where dt is the time since the previous compute() call. Call compute() exactly once per loop.
 * The output is not clipped.
 */
class PDFSController(
    var kP: Double,
    var kD: Double,
    var minKF: Double,
    var maxKF: Double,
    var kStatic: Double
) {
    var feedforwardMultiplier = 1.0
        private set
    var minPosition = Double.NEGATIVE_INFINITY
        private set
    var maxPosition = Double.POSITIVE_INFINITY
        private set
    var errorThreshold = 50.0
        private set
    var target = 0.0
        private set

    private var limitsSet = false
    private var lastPosition = 0.0
    private var hasLastPosition = false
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

    /** Sets a single kF. Throws if this controller uses an interpolated kF (minKF != maxKF). */
    fun setKF(kF: Double): PDFSController {
        if (minKF != maxKF) {
            throw IllegalStateException("setKF() sets a single kF, but this PDFSController has an interpolated kF (minKF != maxKF). Use setConstants() instead.")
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
     * Positions where kF equals minKF and maxKF. Only affects the feedforward interpolation:
     * it does NOT clamp the target or the output.
     */
    fun setLimits(minPosition: Double, maxPosition: Double): PDFSController {
        if (!(minPosition < maxPosition)) {
            throw IllegalArgumentException("setLimits() needs minPosition < maxPosition (got $minPosition, $maxPosition).")
        }
        this.minPosition = minPosition
        this.maxPosition = maxPosition
        limitsSet = true

        return this
    }

    /**
     * The kF used at [position]: minKF at minPosition, maxKF at maxPosition, linear in between,
     * clamped outside. Returns minKF when kF is single or setLimits() was never called.
     */
    fun getKF(position: Double): Double {
        if (!limitsSet || minKF == maxKF) return minKF
        val t = Range.clip((position - minPosition) / (maxPosition - minPosition), 0.0, 1.0)
        return minKF + (maxKF - minKF) * t
    }

    /**
     * Forgets the previous position, so the next compute() uses velocity 0. Call it when the
     * controller starts being used again after a pause (or after the position was reset).
     */
    fun reset(): PDFSController {
        hasLastPosition = false

        return this
    }

    fun compute(currentPosition: Double, targetPosition: Double): Double {
        target = targetPosition
        return compute(currentPosition)
    }

    fun compute(currentPosition: Double): Double {
        val error = target - currentPosition

        val dt = timer.seconds()
        timer.reset()
        val currentVelocity =
            if (hasLastPosition && dt > 1e-6) (currentPosition - lastPosition) / dt else 0.0
        lastPosition = currentPosition
        hasLastPosition = true

        val feedforwardPower = feedforwardMultiplier * getKF(currentPosition)
        val staticPower = if (abs(error) < errorThreshold) sign(error) * kStatic else 0.0

        return kP * error - kD * currentVelocity + staticPower + feedforwardPower
    }

    /**
     * @param multiplier value between -1 and 1
     * Example: consider a pivoting arm, you would want the feedforward
     * to scale with the cosine of the arm's angle from horizontal:
     * for the pivot motor:
        ```
            compute(){
                //...
                controller.setFeedforwardMultiplier(Math.cos(angle));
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
