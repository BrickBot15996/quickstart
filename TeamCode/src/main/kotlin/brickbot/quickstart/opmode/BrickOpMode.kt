package brickbot.quickstart.opmode

import android.os.Environment
import android.util.Base64
import android.util.Log
import brickbot.quickstart.follower.Localizer
import brickbot.quickstart.commandbase.CommandScheduler
import brickbot.quickstart.devices.DeviceManager
import brickbot.quickstart.devices.HubManager
import brickbot.quickstart.follower.Pose
import brickbot.quickstart.subsystems.Robot
import brickbot.quickstart.recordautonomous.Bindings
import brickbot.quickstart.recordautonomous.RecordingData
import brickbot.quickstart.recordautonomous.RobotState
import brickbot.quickstart.subsystems.SubsystemManager
import brickbot.quickstart.updatable.UpdatableManager
import com.qualcomm.robotcore.eventloop.opmode.Autonomous
import com.qualcomm.robotcore.eventloop.opmode.LinearOpMode
import com.qualcomm.robotcore.eventloop.opmode.TeleOp
import com.qualcomm.robotcore.hardware.Gamepad
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.lang.reflect.Modifier
import kotlin.concurrent.thread

/**
 * This is the OpMode class that you need to extend whenever you want to create a new OpMode.
 *
 * There are 8 available annotation types for this class:
 * 1. `@TeleOp` - Marks this OpMode as TeleOp and makes it show up in the TeleOp list on the driver station.
 * 2. `@Autonomous` - Marks this OpMode as Autonomous and makes it show up in the Autonomous list on the driver station.
 * 3. `@Disabled` - Hides this OpMode on the driver station.
 * 4. `@Bindings` - Accepts your bindings class so the OpMode can call the `update()` method with
 * the gamepads as parameters.
 * 5. `@Localizer` - Accepts your localizer class. The OpMode creates it, initializes it and updates it
 * every loop. Read it through `localizer`. Required for `@Recording` OpModes.
 * 6. `@Recording` - Marks this OpMode as Recording, giving you the functionality to save a 30-second
 * sequence of robot and gamepad states to a file so they can be replayed.
 * 7. `@Playback` - Marks this OpMode as Playback, allowing you to play a previous recording of a
 * 30-second TeleOp sequence.
 * 8. `@Robot` - Accepts your robot singleton, so the OpMode can call its `init()`, `teleOpInit()` or
 * `autonomousInit()`, and `update()` methods.
 *
 * There are 4 available functions at your disposal to override:
 * - `onInit()` - This method runs once when init is pressed on the driver station.
 * - `initLoop()` - This method runs continuously after `onInit()`, until start is pressed on the driver station,
 * - `onStart()` - This method runs once after start is pressed on the driver station.
 * - `run()` - This method run continuously after `onStart()`, until stop is pressed on the driver station.
 *
 * There are 6 user-accessible features inside BrickOpMode:
 * 1. `commandScheduler` - The globally unique instance of `CommandScheduler`.
 * 2. `subsystemManager` - The globally unique instance of `SubsystemManager`.
 * 3. `updatableManager` - The globally unique instance of `UpdatableManager`.
 * 4. `hubManager` - The globally unique instance of `HubManager`.
 * 5. `localizer` - The localizer passed in `@Localizer`.
 * 6. `playbackPose` - Where the robot was at this moment of the recording (`@Playback` only).
 *
 * How the `@Recording` works:
 * - `onRecordingStart()` - This method can be overridden. It gets called at the start of a recording
 * and can be used to simulate the behavior at the start of autonomous (e.g. Having the flywheel spin
 * up at the start of the simulation, so it can be accurately reproduced in playback).
 * - `onRecordingEnd()` - This method can be overridden. It gets called 30 seconds after the start
 * of a recording. It generally should be used to go back to the state previous to the recording starting
 * (referring to the previous example, this method could turn off the flywheel, in preparation for
 * another recording in the same OpMode run).
 * - Pressing `share` starts the recording, and it automatically counts to 30 seconds.
 * - After the 30 seconds are up, both gamepads will start rumbling for about 2 seconds, trying to
 * alert the drivers that any input after that point will not be saved.
 * - After the end of a recording, you can press the `touchpad` to save the robot and gamepad states
 * to the file passed in the `@Recording` annotation. The file will show up on the REV Control Hub
 * inside "FIRST/recordings". WARNING: If you try to save a file as "Autonomous.json", the filename
 * might change to "Autonomous1.json" or "Autonomous2.json" or so on, to avoid deleting previously
 * recorded files.
 *
 * How the `@Playback` works:
 * - The recording is read on INIT, which fails with an error if the file is missing or empty.
 * - After START, the recorded gamepads are passed to your `Bindings` with the original timing. The
 * real gamepads are ignored.
 * - When the recording ends, `Bindings` receives released gamepads.
 * - The driving is not corrected with the localizer. Use `playbackPose` if you want to do that.
 *
 * @see TeleOp
 * @see Autonomous
 * @see brickbot.quickstart.opmode.annotations.Bindings
 * @see brickbot.quickstart.opmode.annotations.Localizer
 * @see brickbot.quickstart.opmode.annotations.Recording
 * @see brickbot.quickstart.opmode.annotations.Playback
 * @see brickbot.quickstart.opmode.annotations.Robot
 * @see CommandScheduler
 * @see SubsystemManager
 * @see UpdatableManager
 * @see HubManager
 * @see DeviceManager
 */
abstract class BrickOpMode: LinearOpMode() {
    // This is the infrastructure
    protected val commandScheduler = CommandScheduler
    protected val subsystemManager = SubsystemManager
    protected val updatableManager = UpdatableManager
    protected val hubManager = HubManager

    // This is the robot passed by the user to have its init and update methods called
    private var internalRobot: Robot? = null

    // This inits all the devices in the hardwareMap
    private val deviceManager = DeviceManager

    // This is used to determine the average loop times
    private var opModeStartTimestamp = 0L
    private var loopCount = 0
    protected var loopFrequency: Double = 0.0

    // This is used to record a TeleOp sequence and play it back as autonomous
    private lateinit var bindings: Bindings
    private lateinit var stateFilename: String
    // Written by the thread that saves the file
    @Volatile private var saveStatus: String? = null
    private var latestRecordingData = RecordingData()
    private var isRecording = false

    private var readStates = listOf<RobotState>()
    private var nextStateIndex = 0
    private val playbackGamepad1 = Gamepad()
    private val playbackGamepad2 = Gamepad()

    /**
     * The localizer passed in `@Localizer`. Only available in OpModes with that annotation.
     */
    protected lateinit var localizer: Localizer
        private set

    /**
     * Where the robot was at this moment of the recording. Null outside a `@Playback` OpMode,
     * before the first recorded state and after the last one.
     */
    protected var playbackPose: Pose? = null
        private set

    private var teleOpAnnotation: TeleOp? = null
    private var autonomousAnnotation: Autonomous? = null

    private var recordingAnnotation: brickbot.quickstart.opmode.annotations.Recording? = null
    private var playbackAnnotation: brickbot.quickstart.opmode.annotations.Playback? = null
    private var bindingsAnnotation: brickbot.quickstart.opmode.annotations.Bindings? = null
    private var localizerAnnotation: brickbot.quickstart.opmode.annotations.Localizer? = null
    private var robotAnnotation: brickbot.quickstart.opmode.annotations.Robot? = null

    /**
     * This method is called once when the driver hits INIT.
     */
    abstract fun onInit()

    /**
     * This method is called repeatedly after driver hits INIT, but before they hit START.
     */
    abstract fun initLoop()

    /**
     * This method is called once when the driver hits START.
     */
    abstract fun onStart()

    /**
     * This method is called repeatedly after driver hits START.
     */
    abstract fun run()

    /**
     * This method is called at the start of a TeleOp recording.
     */
    open fun onRecordingStart() { }

    /**
     * This method is called at the end of a TeleOp recording.
     */
    open fun onRecordingEnd() { }

    override fun runOpMode() {
        // This checks for all annotations of interest, ensures they make sense
        // and then reads the data from them
        handleAnnotations()

        initInfrastructure()

        telemetry.addLine("Infrastructure has finished setting up.")
        telemetry.update()

        // This is the user's onInit method
        onInit()

        telemetry.addLine("OnInit has finished running.")
        telemetry.update()

        while (!isStarted() && !isStopRequested) {
            // This is the user's initLoop method
            initLoop()

            runInfrastructure()

            telemetry.addLine("InitLoop is running. OpMode should be ready for start.")
            telemetry.update()
        }
        waitForStart()

        // This timestamp is used to calculate the loop times
        opModeStartTimestamp = System.nanoTime()
        // This is the user's onStart method
        onStart()
        while (opModeIsActive() && !isStopRequested) {
            // This is the user's run method that runs until stop is requested or the OpMode ends
            run()
            runInfrastructure()

            if (isRecordingOpMode()) {
                updateRecording()
            }

            if (isPlaybackOpMode()) {
                updatePlayback()
                bindings.update(playbackGamepad1, playbackGamepad2)
            } else {
                bindings.update(gamepad1, gamepad2)
            }

            loopFrequency = ++loopCount / ((System.nanoTime() - opModeStartTimestamp) * 1e-9)
            telemetry.addData("Loop frequency:",(""+ loopFrequency + "Hz"))

            telemetry.update()
        }

        stopInfrastructure()
    }

    private fun initInfrastructure() {
        commandScheduler.reset()

        // This calls the init methods automatically for all devices
        deviceManager.initDevices(hardwareMap)

        // This calls the init methods automatically for all subsystems
        subsystemManager.init(hardwareMap)

        // This grabs the hubs from the hardware map
        hubManager.init(hardwareMap)

        if (submittedLocalizer()) {
            localizer.init(hardwareMap)
        }

        // This block calls the default init method and the opMode type specific init methods
        internalRobot?.let {
            it.init(hardwareMap)
            if (isAutonomous()) it.autonomousInit() else it.teleOpInit()
        }
    }

    /**
     * This method runs the commandScheduler and subsystemManager during init and run.
     * If any other infrastructure gets written, it should be called inside here.
     */
    private fun runInfrastructure() {
        if (submittedLocalizer()) {
            localizer.update()
        }
        internalRobot?.update()
        commandScheduler.run()
        subsystemManager.run()
        updatableManager.run()
        hubManager.clearCache()
    }

    private fun stopInfrastructure() {
        updatableManager.clear()
        commandScheduler.reset()
    }

    private fun handleAnnotations() {
        // OpMode type annotations
        teleOpAnnotation = this.javaClass.getAnnotation(TeleOp::class.java)
        autonomousAnnotation = this.javaClass.getAnnotation(Autonomous::class.java)

        // Additional BrickBot annotations
        recordingAnnotation = this.javaClass.getAnnotation(
            brickbot.quickstart.opmode.annotations.Recording::class.java
        )
        playbackAnnotation = this.javaClass.getAnnotation(
            brickbot.quickstart.opmode.annotations.Playback::class.java
        )
        bindingsAnnotation = this.javaClass.getAnnotation(
            brickbot.quickstart.opmode.annotations.Bindings::class.java
        )
        localizerAnnotation = this.javaClass.getAnnotation(
            brickbot.quickstart.opmode.annotations.Localizer::class.java
        )

        robotAnnotation = this.javaClass.getAnnotation(
            brickbot.quickstart.opmode.annotations.Robot::class.java
        )

        checkAnnotationsMakeSense()

        // The robot and the bindings construct the devices and subsystems, so they have to exist
        // before initInfrastructure()
        internalRobot = robotAnnotation?.let { getRobotInstance(it.robot.java) }
        bindings = bindingsAnnotation!!.bindings.java.getDeclaredConstructor().newInstance()
        localizerAnnotation?.let {
            localizer = it.localizer.java.getDeclaredConstructor().newInstance()
        }

        handleFilename()
    }

    private fun handleFilename() {
        stateFilename = if (isRecordingOpMode()) recordingAnnotation!!.filename
        else if (isPlaybackOpMode()) playbackAnnotation!!.filename
        else "autonomous"

        // Accept both "auto" and "auto.json"
        stateFilename = stateFilename.replace(Regex("\\.json$", RegexOption.IGNORE_CASE), "")
            .ifBlank { "autonomous" }

        if (isPlaybackOpMode()) {
            readFile()
        }
    }

    private fun checkAnnotationsMakeSense() {
        if (isAutonomous()) {
            if (isRecordingOpMode()) {
                throw RuntimeException("An Autonomous cannot be an @Recording annotated OpMode.")
            }
            if (isPlaybackOpMode() && !submittedBindings()) {
                throw RuntimeException("You need to add an @Bindings annotation containing the Bindings to be able to playback a recording.")
            }
        } else if (isTeleOp()) {
            if (!submittedBindings()) {
                throw RuntimeException("You need to add an @Bindings annotation containing the Bindings to be able to control the robot in TeleOp.")
            }
            if (isPlaybackOpMode()) {
                throw RuntimeException("A TeleOp cannot be an @Playback annotated OpMode.")
            }
            if (isRecordingOpMode() && !submittedLocalizer()) {
                throw RuntimeException("You need to add an @Localizer annotation containing the Localizer to be able to record a TeleOp sequence.")
            }
        } else {
            throw RuntimeException("Your OpMode needs to be annotated as @Autonomous or @TeleOp.")
        }
    }

    /**
     * The robot has to be the same instance the user's code works with, so it's never constructed
     * here: it's taken from a static `getInstance()` or from the `INSTANCE` of a Kotlin object.
     */
    private fun getRobotInstance(robotClass: Class<out Robot>): Robot {
        val getter = robotClass.methods.firstOrNull {
            it.name == "getInstance" && it.parameterTypes.isEmpty() && Modifier.isStatic(it.modifiers)
        }
        val instance = if (getter != null) getter.invoke(null)
        else robotClass.fields.firstOrNull {
            it.name == "INSTANCE" && Modifier.isStatic(it.modifiers)
        }?.get(null)

        return instance as? Robot ?: throw RuntimeException(
            "${robotClass.simpleName} is passed in @Robot, so it needs a public static getInstance() method that returns it."
        )
    }

    /**
     * Runs right before the bindings, so the recorded gamepads match what the bindings receive.
     */
    private fun updateRecording() {
        if (gamepad1.shareWasReleased()) {
            latestRecordingData = RecordingData()
            latestRecordingData.startTimestamp = System.nanoTime()
            isRecording = true
            onRecordingStart()
        }
        // Read every loop, otherwise a press during the recording would be remembered until its end
        val saveRequested = gamepad1.touchpadWasReleased()

        if (isRecording) {
            val now = System.nanoTime()
            val elapsed = now - latestRecordingData.startTimestamp

            if (elapsed > RECORDING_LENGTH_NS) {
                isRecording = false
                onRecordingEnd()
                gamepad1.rumble(2000)
                gamepad2.rumble(2000)
            } else {
                latestRecordingData.addState(
                    RobotState(now, gamepad1.toByteArray(), gamepad2.toByteArray(), localizer.getPosition())
                )
                telemetry.addData("Recording", "%.1f s", elapsed * 1e-9)
            }
        } else if (saveRequested && latestRecordingData.stateList.isNotEmpty()) {
            saveRecording(latestRecordingData.stateList)
        }

        saveStatus?.let { telemetry.addData("Last recording", it) }
    }

    private fun updatePlayback() {
        val elapsed = System.nanoTime() - opModeStartTimestamp

        // The end is reached one loop after the last state, so that state is still played.
        // Without the reset, the robot would keep driving with the last recorded input.
        if (nextStateIndex >= readStates.size) {
            playbackGamepad1.reset()
            playbackGamepad2.reset()
            playbackPose = null
            return
        }

        // Go through every state that is due, so a slower loop doesn't miss short button presses
        while (nextStateIndex < readStates.size && readStates[nextStateIndex].timestamp <= elapsed) {
            val state = readStates[nextStateIndex++]
            playbackGamepad1.fromByteArray(state.gamepad1State)
            playbackGamepad2.fromByteArray(state.gamepad2State)
            playbackPose = state.pose
        }
    }

    private fun readFile() {
        val file = File(recordingsFolder(), "$stateFilename.json")

        // Fail on INIT, while it can still be noticed, instead of doing nothing in autonomous
        readStates = try {
            val jsonArray = JSONArray(file.readText())

            List(jsonArray.length()) { i ->
                val obj = jsonArray.getJSONObject(i)

                RobotState(
                    obj.getLong("timestamp"),
                    // The gamepads are saved as Base64 strings
                    Base64.decode(obj.getString("gamepad1State"), Base64.NO_WRAP),
                    Base64.decode(obj.getString("gamepad2State"), Base64.NO_WRAP),
                    Pose(obj.getDouble("x"), obj.getDouble("y"), obj.getDouble("heading"))
                )
            }
        } catch (e: Exception) {
            throw RuntimeException("Could not read the recording ${file.path}: ${e.message}", e)
        }

        if (readStates.isEmpty()) {
            throw RuntimeException("The recording ${file.path} is empty.")
        }
    }

    /**
     * Saves on another thread, because writing the file takes long enough to freeze the robot
     * with its last motor powers.
     */
    private fun saveRecording(states: List<RobotState>) {
        saveStatus = "saving..."

        thread(name = "SaveRecording") {
            var file: File? = null

            try {
                val folder = recordingsFolder()
                folder.mkdirs()

                // createNewFile() is false if the file exists, so older recordings are never overwritten
                file = generateSequence(0) { it + 1 }
                    .map { File(folder, "$stateFilename${if (it == 0) "" else "$it"}.json") }
                    .first { it.createNewFile() }

                val robotStateArray = JSONArray()
                for (state in states) {
                    val stateNode = JSONObject()

                    stateNode.put("timestamp", state.timestamp)

                    // Encode the byte arrays into Base64 strings for JSON compatibility
                    stateNode.put("gamepad1State", Base64.encodeToString(state.gamepad1State, Base64.NO_WRAP))
                    stateNode.put("gamepad2State", Base64.encodeToString(state.gamepad2State, Base64.NO_WRAP))

                    stateNode.put("x", state.pose.x)
                    stateNode.put("y", state.pose.y)
                    stateNode.put("heading", state.pose.heading)

                    robotStateArray.put(stateNode)
                }

                file.writeText(robotStateArray.toString())
                saveStatus = "saved as ${file.name}"
            } catch (e: Exception) {
                Log.e("BrickOpMode", "Error saving the recording", e)
                file?.delete()
                saveStatus = "NOT SAVED: ${e.message}"
            }
        }
    }

    private fun recordingsFolder(): File {
        return File(Environment.getExternalStorageDirectory(), "FIRST/recordings")
    }

    private fun isAutonomous(): Boolean {
        return autonomousAnnotation != null
    }

    private fun isTeleOp(): Boolean {
        return teleOpAnnotation != null
    }

    private fun isRecordingOpMode(): Boolean {
        return recordingAnnotation != null
    }

    private fun isPlaybackOpMode(): Boolean {
        return playbackAnnotation != null
    }

    private fun submittedBindings(): Boolean {
        return bindingsAnnotation != null
    }

    private fun submittedLocalizer(): Boolean {
        return localizerAnnotation != null
    }

    private companion object {
        const val RECORDING_LENGTH_NS = 30_000_000_000L
    }
}
