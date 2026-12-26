package com.findtag.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.graphics.ImageFormat;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.AudioManager;
import android.media.Image;
import android.media.ImageReader;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Size;
import android.util.SizeF;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.Toast;

import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Finds a tag that is close by: the camera picture with a marker towards the tag.
 * From afar the direction comes from turning round (see Direction) and is a guess. Once the tag is
 * in view it blinks its light, and the camera finds exactly where that is (see Blink).
 * The picture is only looked at and shown on the screen, never saved or sent.
 */
@SuppressLint("MissingPermission") // the camera is opened only after checking
public class ArActivity extends Activity
        implements SensorEventListener, TagService.Listener, TextureView.SurfaceTextureListener {
    private static final long QUIET_MS = 5_000;
    // "very close" starts and ends at different strengths, so that it does not flicker
    private static final int NEAR_IN = -62, NEAR_OUT = -68;
    private static final long LIGHT_MS = 58_000;           // the tag blinks for a minute when asked
    private static final long PICTURE_MIDDLE_NS = 12_000_000; // a picture's time is when it began

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Direction direction = new Direction();
    private final Signal signal = new Signal();
    private boolean near;
    private ToneGenerator tone; // the phone's own beeps
    private boolean soundOn;
    private final float[] matrix = new float[9];
    private TextureView picture;
    private ArView overlay;
    private SensorManager sensors;
    private CameraDevice camera;
    private Size preview;
    private boolean opening, resumed, hasCompass;
    private String id = "", name = "";
    private float heading = Float.NaN;
    private boolean upright = true;
    private long heardAt;
    private final float[] sensed = new float[9];
    private final Motion motion = new Motion();
    private long pictureAt;           // when the last camera picture appeared on the screen
    private HandlerThread eyesThread; // looks at the pictures, away from the main thread
    private Handler eyes;
    private ImageReader pictures;
    private Blink blink;              // used on that thread only
    private Size small;
    private float smallFocal;
    private int chipDegrees = 90;
    private volatile long lightUntil; // the tag's light blinks until then; 0: it does not
    private long lightSince;
    private boolean lightOffered;
    private float[] spot;             // direction of the light in the room, or null
    private long spotAt;
    private byte askingFor;           // what to send once Android has given permission

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            draw();
            handler.postDelayed(this, 100);
        }
    };

    /** A beep, and a tick in the hand once the tag is close; both come faster the closer it is. */
    private final Runnable buzz = new Runnable() {
        @Override
        public void run() {
            long now = SystemClock.elapsedRealtime();
            float level = signal.level(now);
            long wait = 500;
            if (!Float.isNaN(level)) {
                float strength = Signal.strength(level);
                wait = (long) (1500 - 1300 * strength);
                if (soundOn && tone != null) {
                    tone.startTone(near ? ToneGenerator.TONE_PROP_BEEP2 : ToneGenerator.TONE_PROP_BEEP, near ? 150 : 60);
                }
                if (level >= -74) {
                    Vibrator motor = (Vibrator) getSystemService(VIBRATOR_SERVICE);
                    motor.vibrate(VibrationEffect.createOneShot(25, VibrationEffect.DEFAULT_AMPLITUDE));
                }
            }
            handler.postDelayed(this, wait);
        }
    };

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        id = String.valueOf(getIntent().getStringExtra("id"));
        name = String.valueOf(getIntent().getStringExtra("name"));
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        sensors = (SensorManager) getSystemService(SENSOR_SERVICE);

        picture = new TextureView(this);
        picture.setSurfaceTextureListener(this);
        overlay = new ArView(this, matrix);
        Button back = Ui.pill(this, "Back", Ui.CREAM, Ui.INK);
        back.setOnClickListener(v -> finish());
        Button again = Ui.pill(this, "Scan again", Ui.CREAM, Ui.INK);
        again.setOnClickListener(v -> {
            direction.clear();
            draw();
        });

        FrameLayout page = new FrameLayout(this);
        page.setBackgroundColor(Ui.INK);
        page.addView(picture);
        page.addView(overlay);
        int gap = Ui.dp(this, 20);
        FrameLayout.LayoutParams left = new FrameLayout.LayoutParams(Ui.dp(this, 110), Ui.dp(this, 48),
                Gravity.BOTTOM | Gravity.START);
        left.setMargins(gap, gap, gap, gap * 2);
        FrameLayout.LayoutParams right = new FrameLayout.LayoutParams(Ui.dp(this, 150), Ui.dp(this, 48),
                Gravity.BOTTOM | Gravity.END);
        right.setMargins(gap, gap, gap, gap * 2);
        page.addView(back, left);
        page.addView(again, right);

        soundOn = getSharedPreferences("findtag", 0).getBoolean("beeps", true);
        Button sound = Ui.pill(this, soundOn ? "Sound on" : "Sound off", Ui.CREAM, Ui.INK);
        sound.setOnClickListener(v -> {
            soundOn = !soundOn;
            sound.setText(soundOn ? "Sound on" : "Sound off");
            getSharedPreferences("findtag", 0).edit().putBoolean("beeps", soundOn).apply();
        });
        Button ring = Ui.pill(this, "Ring the tag", Ui.RED, Ui.CREAM);
        ring.setOnClickListener(v -> ask(Ring.SOUND, true));
        FrameLayout.LayoutParams topLeft = new FrameLayout.LayoutParams(Ui.dp(this, 130), Ui.dp(this, 48),
                Gravity.TOP | Gravity.START);
        topLeft.setMargins(gap, gap * 2, gap, gap);
        FrameLayout.LayoutParams topRight = new FrameLayout.LayoutParams(Ui.dp(this, 160), Ui.dp(this, 48),
                Gravity.TOP | Gravity.END);
        topRight.setMargins(gap, gap * 2, gap, gap);
        page.addView(sound, topLeft);
        page.addView(ring, topRight);
        Button exact = Ui.pill(this, "Show the exact spot", Scene.GREEN, Ui.INK);
        exact.setOnClickListener(v -> ask(Ring.LIGHT, true));
        FrameLayout.LayoutParams below = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                Ui.dp(this, 48), Gravity.TOP);
        below.setMargins(gap, gap * 2 + Ui.dp(this, 56), gap, gap);
        page.addView(exact, below);
        setContentView(page);

        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, 1);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        TagService.listener = this;
        TagService.resume(this);
        // the "game" sensor ignores the compass, which iron and wiring indoors would upset
        Sensor turn = sensors.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR);
        if (turn == null) turn = sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        hasCompass = turn != null && sensors.registerListener(this, turn, 10_000); // 100 times a second
        eyesThread = new HandlerThread("eyes");
        eyesThread.start();
        eyes = new Handler(eyesThread.getLooper());
        openCamera();
        try {
            tone = new ToneGenerator(AudioManager.STREAM_MUSIC, ToneGenerator.MAX_VOLUME);
        } catch (RuntimeException e) {
            tone = null; // no free sound channel; vibration still works
        }
        handler.post(tick);
        handler.post(buzz);
    }

    @Override
    protected void onPause() {
        resumed = false;
        handler.removeCallbacks(tick);
        handler.removeCallbacks(buzz);
        if (tone != null) tone.release();
        tone = null;
        TagService.listener = null;
        sensors.unregisterListener(this);
        if (camera != null) camera.close();
        camera = null;
        ImageReader done = pictures;
        pictures = null;
        eyes.post(() -> {
            blink = null;
            if (done != null) done.close();
        });
        eyesThread.quitSafely();
        lightUntil = 0;
        spot = null;
        super.onPause();
    }

    @Override
    public void heard(String tagId, int strength) {
        if (!tagId.equals(id)) return;
        long now = SystemClock.elapsedRealtime();
        signal.add(strength, now);
        heardAt = now;
        if (!near && upright && !Float.isNaN(heading)) direction.add(heading, strength, now);
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        SensorManager.getRotationMatrixFromVector(sensed, event.values);
        motion.add(event.timestamp, sensed);
        // with a picture on the screen, the drawing follows the picture instead (onSurfaceTextureUpdated)
        if (SystemClock.elapsedRealtime() - pictureAt > 300) System.arraycopy(sensed, 0, matrix, 0, 9);
        // the back camera looks along the phone's minus z axis
        float east = -sensed[2], north = -sensed[5], up = -sensed[8];
        upright = Math.abs(up) < 0.85f;
        if (upright) heading = (float) Math.toDegrees(Math.atan2(east, north));
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
    }

    private void draw() {
        long now = SystemClock.elapsedRealtime();
        float level = signal.level(now);
        if (now > lightUntil) spot = null;
        overlay.light(now < lightUntil, spot);
        if (now < lightUntil) {
            overlay.closeness(Float.isNaN(level) ? "" : "Signal " + Math.round(level) + " dBm", -1);
            overlay.show(name, spot != null ? "HERE IT IS" : "LOOK AROUND SLOWLY",
                    spot != null ? "The pin's point is on the tag's light"
                            : now - lightSince < 15_000 ? "The tag's light is blinking. Point the camera at each place"
                            : "Light not seen. It may be covered: open the bag, or ring it",
                    true, heading, Float.NaN, 0, direction.levels(now), -1);
            return;
        }
        if (heardAt == 0 || now - heardAt > QUIET_MS || Float.isNaN(level)) {
            near = false;
            overlay.closeness("", -1);
            overlay.show(name, "SEARCHING…", TagService.running
                    ? "Not in Bluetooth range yet. Walk around." : "Turn on Bluetooth and Location.",
                    false, heading, Float.NaN, 0, direction.levels(now), -1);
            return;
        }
        // walls and bodies change signal strength a lot, so say how close in words, never in metres
        float strength = Signal.strength(level);
        int trend = signal.trend(now);
        String moving = trend > 0 ? "  ▲ CLOSER" : trend < 0 ? "  ▼ FARTHER" : "";
        String reading = "Signal " + Math.round(level) + " dBm";
        near = level >= (near ? NEAR_OUT : NEAR_IN);
        if (near) {
            direction.clear(); // this close the body hides nothing, so old directions mislead
            if (!lightOffered && mayConnect()) {
                lightOffered = true; // once by itself; after that there is the button
                ask(Ring.LIGHT, false);
            }
            overlay.closeness(reading, strength);
            overlay.show(name, "VERY CLOSE" + moving, "It is right around you. Press Show the exact spot",
                    true, heading, Float.NaN, 0, direction.levels(now), -1);
            return;
        }
        String words = (level >= -74 ? "CLOSE" : level >= -85 ? "FAR" : "VERY FAR") + moving;
        // how far away the 3D pin stands: only nearer or farther, not real metres
        float depth = level >= -74 ? 3.3f : level >= -85 ? 4.5f : 6;
        float way = direction.estimate(now);
        float turned = direction.covered(now);
        float bearing = Float.NaN;
        String hint;
        if (!hasCompass) {
            hint = "This phone cannot sense turning: distance only";
            turned = -1;
        } else if (way < 0) {
            hint = !upright ? "Hold the phone up, as if taking a photo" : turned < 0.7f ? "Stand still, phone at your chest, turn round slowly"
                    : "No clear direction. Walk a few steps and turn again";
        } else {
            bearing = way; // stays up while the phone is tipped to look at the floor
            hint = "Direction is a rough guess. Walk that way, watch for CLOSER";
        }
        overlay.closeness(reading, -1);
        overlay.show(name, words, hint, true, heading, bearing, depth, direction.levels(now), turned);
    }

    private boolean mayConnect() {
        return Build.VERSION.SDK_INT < 31
                || checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED;
    }

    /** Asks the tag for its sound or its light. aloud: tell the user how that went. */
    private void ask(byte request, boolean aloud) {
        if (!mayConnect()) {
            askingFor = request;
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, 2);
            return;
        }
        TagService.Seen seen = TagService.SEEN.get(id);
        boolean here = seen != null && SystemClock.elapsedRealtime() - seen.at < QUIET_MS;
        if (aloud) say("Calling the tag…");
        Ring.send(getApplicationContext(), here ? seen.address : null, request, problem -> {
            if (!problem.equals(Ring.DONE)) {
                if (aloud) say(problem);
            } else if (request == Ring.SOUND) {
                say("Ringing…");
            } else if (resumed) {
                spot = null;
                lightSince = SystemClock.elapsedRealtime();
                lightUntil = lightSince + LIGHT_MS;
                eyes.post(() -> {
                    if (blink != null) blink.clear();
                });
            }
        });
    }

    private void say(String words) {
        Toast.makeText(getApplicationContext(), words, Toast.LENGTH_LONG).show();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (code == 2) {
            if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) ask(askingFor, true);
            return;
        }
        openCamera(); // without the camera the marker still works, on a plain background
    }

    private void openCamera() {
        if (!resumed || opening || camera != null || !picture.isAvailable()
                || checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return;
        CameraManager manager = (CameraManager) getSystemService(CAMERA_SERVICE);
        try {
            for (String lens : manager.getCameraIdList()) {
                CameraCharacteristics about = manager.getCameraCharacteristics(lens);
                Integer facing = about.get(CameraCharacteristics.LENS_FACING);
                if (facing == null || facing != CameraCharacteristics.LENS_FACING_BACK) continue;
                StreamConfigurationMap offers = about.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
                Size[] sizes = offers.getOutputSizes(SurfaceTexture.class);
                preview = sizes[0];
                for (Size size : sizes) { // the first one that is sharp enough and not huge
                    if (size.getWidth() <= 1920 && size.getHeight() <= 1080) {
                        preview = size;
                        break;
                    }
                }
                small = null;
                for (Size size : offers.getOutputSizes(ImageFormat.YUV_420_888)) {
                    // the same shape as the picture on the screen, so that both show the same view
                    boolean same = Math.abs(size.getWidth() * preview.getHeight() - size.getHeight() * preview.getWidth())
                            < 16 * preview.getWidth();
                    if (same && size.getWidth() <= 1280 && size.getWidth() >= 640
                            && (small == null || size.getWidth() > small.getWidth())) small = size;
                }
                measure(about);
                opening = true;
                manager.openCamera(lens, cameraState, handler);
                return;
            }
        } catch (CameraAccessException | SecurityException e) {
            opening = false;
        }
    }

    /** How wide the lens sees, so that the 3D pin stays put against the real room. */
    private void measure(CameraCharacteristics about) {
        SizeF chip = about.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE);
        float[] focal = about.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS);
        if (chip == null || focal == null || focal.length == 0) return;
        double longSide = chip.getWidth() / (2 * focal[0]);
        overlay.lens(longSide, longSide * preview.getHeight() / preview.getWidth());
        if (small != null) smallFocal = (float) (small.getWidth() / (2 * longSide));
        Integer turned = about.get(CameraCharacteristics.SENSOR_ORIENTATION);
        chipDegrees = turned == null ? 90 : turned;
    }

    private final CameraDevice.StateCallback cameraState = new CameraDevice.StateCallback() {
        @Override
        public void onOpened(CameraDevice device) {
            opening = false;
            if (!resumed || !picture.isAvailable()) {
                device.close();
                return;
            }
            camera = device;
            show(device);
        }

        @Override
        public void onDisconnected(CameraDevice device) {
            opening = false;
            device.close();
            camera = null;
        }

        @Override
        public void onError(CameraDevice device, int error) {
            onDisconnected(device);
        }
    };

    /** Off the main thread: looks for the tag's light in one picture. */
    private void look(ImageReader reader) {
        try (Image image = reader.acquireLatestImage()) {
            if (image == null || SystemClock.elapsedRealtime() > lightUntil) return;
            long taken = sinceBoot(image.getTimestamp()) + PICTURE_MIDDLE_NS;
            float[] pose = new float[9];
            if (!motion.at(taken, pose)) return;
            if (blink == null) blink = new Blink(image.getWidth(), image.getHeight(), smallFocal, chipDegrees);
            Image.Plane y = image.getPlanes()[0], u = image.getPlanes()[1];
            brightness = copy(y.getBuffer(), brightness);
            blueness = copy(u.getBuffer(), blueness);
            blink.picture(brightness, y.getRowStride(), blueness, u.getRowStride(), u.getPixelStride(), pose, taken / 1e9);
            float[] found = blink.spot(taken / 1e9);
            handler.post(() -> seen(found));
        } catch (IllegalStateException e) {
            // the camera is closing
        }
    }

    /** Keeps the spot while it is out of the picture; drops it when it is in the picture but dark. */
    private void seen(float[] found) {
        long now = SystemClock.elapsedRealtime();
        if (now > lightUntil) return;
        boolean outside = spot != null
                && -(sensed[2] * spot[0] + sensed[5] * spot[1] + sensed[8] * spot[2]) < 0.85f;
        if (found != null || outside) spotAt = now;
        if (found != null) spot = found;
        else if (now - spotAt > 2_500) spot = null;
    }

    private byte[] brightness = new byte[0], blueness = new byte[0]; // used by look() only

    private static byte[] copy(ByteBuffer from, byte[] into) {
        if (into.length < from.remaining()) into = new byte[from.remaining()];
        from.get(into, 0, from.remaining());
        return into;
    }

    /** Cameras count time either from start-up or without the time spent asleep; sensors do the first. */
    private static long sinceBoot(long nanos) {
        long asleep = SystemClock.elapsedRealtimeNanos() - System.nanoTime();
        long age = System.nanoTime() - nanos;
        return age >= 0 && age < 1_000_000_000L ? nanos + asleep : nanos;
    }

    private void show(CameraDevice device) {
        show(device, true);
    }

    private void show(CameraDevice device, boolean withEyes) {
        SurfaceTexture texture = picture.getSurfaceTexture();
        texture.setDefaultBufferSize(preview.getWidth(), preview.getHeight());
        fill();
        List<Surface> targets;
        Surface surface = new Surface(texture);
        if (small != null && smallFocal > 0 && withEyes) {
            pictures = ImageReader.newInstance(small.getWidth(), small.getHeight(), ImageFormat.YUV_420_888, 3);
            pictures.setOnImageAvailableListener(this::look, eyes);
            targets = Arrays.asList(surface, pictures.getSurface());
        } else {
            targets = Collections.singletonList(surface);
        }
        try {
            CaptureRequest.Builder request = device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);
            for (Surface target : targets) request.addTarget(target);
            // the picture must follow the phone exactly, or things in the room would seem to swim
            request.set(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
                    CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_OFF);
            request.set(CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE,
                    CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_OFF);
            request.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
            device.createCaptureSession(targets, new CameraCaptureSession.StateCallback() {
                @Override
                public void onConfigured(CameraCaptureSession session) {
                    if (camera != device) return;
                    try {
                        session.setRepeatingRequest(request.build(), null, handler);
                    } catch (CameraAccessException | IllegalStateException e) {
                        // the screen is closing
                    }
                }

                @Override
                public void onConfigureFailed(CameraCaptureSession session) {
                    if (withEyes && camera == device) show(device, false); // at least the picture
                }
            }, handler);
        } catch (CameraAccessException | IllegalStateException e) {
            // no picture; the marker still works
        }
    }

    /** Crops the camera picture to the screen instead of stretching it (portrait only). */
    private void fill() {
        if (preview == null || picture.getWidth() == 0 || picture.getHeight() == 0) return;
        float view = picture.getWidth() / (float) picture.getHeight();
        float image = preview.getHeight() / (float) preview.getWidth();
        Matrix crop = new Matrix();
        crop.setScale(Math.max(1, image / view), Math.max(1, view / image),
                picture.getWidth() / 2f, picture.getHeight() / 2f);
        picture.setTransform(crop);
    }

    @Override
    public void onSurfaceTextureAvailable(SurfaceTexture texture, int width, int height) {
        openCamera();
    }

    @Override
    public void onSurfaceTextureSizeChanged(SurfaceTexture texture, int width, int height) {
        fill();
    }

    @Override
    public boolean onSurfaceTextureDestroyed(SurfaceTexture texture) {
        return true;
    }

    @Override
    public void onSurfaceTextureUpdated(SurfaceTexture texture) {
        // a picture is a little old when it appears: draw things as the phone was held back then
        if (motion.at(sinceBoot(texture.getTimestamp()) + PICTURE_MIDDLE_NS, matrix)) {
            pictureAt = SystemClock.elapsedRealtime();
        }
    }
}
