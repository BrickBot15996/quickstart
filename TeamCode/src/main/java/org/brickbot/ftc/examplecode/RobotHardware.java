package org.brickbot.ftc.examplecode;

import android.widget.AlphabetIndexer;

import com.qualcomm.robotcore.hardware.DcMotor;
import com.qualcomm.robotcore.hardware.Gamepad;
import com.qualcomm.robotcore.hardware.HardwareMap;

import org.brickbot.ftc.examplecode.subsystems.Indexer;
import org.brickbot.ftc.examplecode.subsystems.Intake;
import org.brickbot.ftc.examplecode.subsystems.MecanumDrive;
import org.jetbrains.annotations.NotNull;

import brickbot.quickstart.devices.BrickMotor;
import brickbot.quickstart.subsystems.Robot;

public class RobotHardware extends Robot {
    private static final RobotHardware INSTANCE = new RobotHardware();
    public BrickMotor frontLeft=new BrickMotor("frontLeft");
    public BrickMotor rearLeft=new BrickMotor("rearLeft");
    public BrickMotor frontRight=new BrickMotor("frontRight");
    public BrickMotor rearRight=new BrickMotor("frontRight");
    public BrickMotor intakeMotor=new BrickMotor("intake");
    public BrickMotor indexerMotor=new BrickMotor("indexer");


    public Intake intake;
    public Indexer indexer;
    public MecanumDrive mecanumDrive;

    public Gamepad gamepad1;
    public Gamepad gamepad2;

    private RobotHardware() {
        intake = new Intake();
        indexer= new Indexer();
        mecanumDrive = new MecanumDrive()
                .setDrivingMode(MecanumDrive.DrivingMode.FIELD_CENTRIC)
                .setSteeringBindings(MecanumDrive.SteeringBindings.RIGHT_STICK)
                .setZeroPowerBehavior(DcMotor.ZeroPowerBehavior.BRAKE)
                .setIsLocalizationEnabled(false);
    }

    public static RobotHardware getInstance() {
        return INSTANCE;
    }
    @Override
    public void init(@NotNull HardwareMap hwMap) {
        System.out.println("Init robot");
    }

    @Override
    public void autonomousInit() {

    }

    @Override
    public void teleOpInit() {

    }

    @Override
    public void update() {

    }
}
