package com.findtag.app;

import java.util.ArrayList;
import java.util.List;

/**
 * The 3D things on the camera screen, worked out as flat coloured polygons in painting order.
 * Everything except the guiding arrow stands at a fixed place in the room: the phone's rotation
 * says which way it is being held, so things stay put as it turns and tilts. Walking is not
 * sensed. Plain Java (no Android), so that the pictures can be checked on a computer.
 *
 * Room space is metres east, north and up, with the phone at the middle. Object space is
 * x right, y up, z forward. Camera space is right, up, depth.
 */
final class Scene {
    private static final int RED = 0xFFED4027, CREAM = 0xFFFEF5E1, INK = 0xFF141414;
    static final int GREEN = 0xFF1FBF5B;
    static final float FLOOR = -1.35f;      // the floor, below a phone held up
    private static final float CUT = 0.2f;  // nothing nearer than this is drawn

    static final class Shape {
        final float[] xy; // x0, y0, x1, y1 ...
        final int color;

        Shape(float[] xy, int color) {
            this.xy = xy;
            this.color = color;
        }
    }

    static final class Mesh {
        final float[][] points;
        final int[][] faces; // wound so that the normal points outwards
        final int[] colors;  // one per face

        Mesh(float[][] points, int[][] faces, int[] colors) {
            this.points = points;
            this.faces = faces;
            this.colors = colors;
        }
    }

    /** How the phone is being held and how its camera sees. */
    static final class Lens {
        private final float[] r; // phone to room
        final float focal, cx, cy;

        Lens(float[] rotation, float focal, float width, float height) {
            r = rotation;
            this.focal = focal;
            cx = width / 2;
            cy = height / 2;
        }

        float[] see(float east, float north, float up) {
            return new float[]{r[0] * east + r[3] * north + r[6] * up, r[1] * east + r[4] * north + r[7] * up,
                    -(r[2] * east + r[5] * north + r[8] * up)};
        }
    }

    /** Takes a point of an object to camera space. */
    private interface Place {
        float[] at(float x, float y, float z);
    }

    static final Mesh ARROW = arrowShape();
    static final Mesh PIN = lathe(new float[][]{{0, 0}, {0.22f, 0.35f}, {0.45f, 0.75f}, {0.55f, 1.1f},
            {0.45f, 1.45f}, {0.22f, 1.65f}, {0, 1.72f}}, 18, 3);
    static final Mesh BALL = lathe(new float[][]{{0, -1}, {0.71f, -0.71f}, {1, 0}, {0.71f, 0.71f}, {0, 1}}, 10, -1);

    // ------------------------------------------------------------ the shapes

    /** A thick arrow lying flat, pointing forward. */
    private static Mesh arrowShape() {
        float[][] outline = {{0, 1.15f}, {0.8f, 0.15f}, {0.33f, 0.15f}, {0.33f, -1}, {-0.33f, -1},
                {-0.33f, 0.15f}, {-0.8f, 0.15f}};
        int n = outline.length;
        float[][] points = new float[n * 2][];
        for (int i = 0; i < n; i++) {
            points[i] = new float[]{outline[i][0], 0.17f, outline[i][1]};
            points[n + i] = new float[]{outline[i][0], -0.17f, outline[i][1]};
        }
        int[][] faces = new int[n + 2][];
        int[] colors = new int[n + 2];
        faces[0] = new int[n];
        faces[1] = new int[n];
        for (int i = 0; i < n; i++) {
            faces[0][i] = i;
            faces[1][i] = 2 * n - 1 - i;
            int next = (i + 1) % n;
            faces[2 + i] = new int[]{i, n + i, n + next, next};
        }
        for (int i = 0; i < colors.length; i++) colors[i] = RED;
        return new Mesh(points, faces, colors);
    }

    /** A round shape turned about the upright axis. patched: the band that shows it spinning. */
    private static Mesh lathe(float[][] profile, int around, int patched) { // profile: radius, height
        float[][] points = new float[profile.length * around][];
        for (int k = 0; k < profile.length; k++) {
            for (int s = 0; s < around; s++) {
                double a = 2 * Math.PI * s / around;
                points[k * around + s] = new float[]{(float) (profile[k][0] * Math.cos(a)), profile[k][1],
                        (float) (profile[k][0] * Math.sin(a))};
            }
        }
        int[][] faces = new int[(profile.length - 1) * around][];
        int[] colors = new int[faces.length];
        for (int k = 0; k < profile.length - 1; k++) {
            for (int s = 0; s < around; s++) {
                int next = (s + 1) % around, f = k * around + s;
                faces[f] = new int[]{k * around + s, (k + 1) * around + s, (k + 1) * around + next, k * around + next};
                colors[f] = k == patched && s % 6 < 3 ? CREAM : RED;
            }
        }
        return new Mesh(points, faces, colors);
    }

    // ------------------------------------------------------------ the pictures

    /** Tag not heard: a beam sweeping round the floor of the room, looking for it. */
    static List<Shape> searching(Lens lens, long time) {
        List<Shape> out = new ArrayList<>();
        grid(out, lens, CREAM, 150);
        double from = Math.toRadians(time / 12.0 % 360);
        for (int i = 0; i < 6; i++) { // a wedge that fades towards its tail
            double a = from + i * Math.toRadians(9), b = a + Math.toRadians(9);
            polygon(out, lens, new float[][]{{0, 0, FLOOR},
                    {4 * (float) Math.sin(a), 4 * (float) Math.cos(a), FLOOR},
                    {4 * (float) Math.sin(b), 4 * (float) Math.cos(b), FLOOR}}, alpha(RED, 25 + 22 * i));
        }
        rings(out, lens, time, 2400, CREAM, 0.04f);
        return out;
    }

    /**
     * Turning round: a ball is left hanging in each direction listened to, bigger and redder
     * the stronger the signal was there. The biggest ones show which way the tag is.
     *
     * @param levels signal in dBm for equal pieces of the circle, NaN where not listened yet
     */
    static List<Shape> scanning(Lens lens, float[] levels, long time) {
        List<Shape> out = new ArrayList<>();
        grid(out, lens, CREAM, 150);
        float low = Float.MAX_VALUE, high = -Float.MAX_VALUE;
        for (float level : levels) {
            if (Float.isNaN(level)) continue;
            low = Math.min(low, level);
            high = Math.max(high, level);
        }
        for (int i = 0; i < levels.length; i++) {
            if (Float.isNaN(levels[i])) continue;
            float share = (levels[i] - low) / Math.max(6, high - low); // small flicker stays small
            float bearing = (i + 0.5f) * 360 / levels.length;
            float east = 3 * (float) Math.sin(Math.toRadians(bearing));
            float north = 3 * (float) Math.cos(Math.toRadians(bearing));
            float up = -0.55f + 0.04f * (float) Math.sin(time / 350.0 + i);
            float size = 0.07f + 0.2f * share;
            disc(out, lens, east, north, size * 0.9f, alpha(INK, 70));
            post(out, lens, east, north, bearing, 0.012f, FLOOR, up, alpha(CREAM, 90));
            draw(out, BALL, standing(lens, east, north, up, 0, size), lens, mix(CREAM, RED, share), 255);
        }
        return out;
    }

    /**
     * The direction is known: a pin standing on the floor that way, a beam of light above it
     * and arrows on the floor leading to it.
     */
    static List<Shape> found(Lens lens, float bearing, float distance, long time) {
        List<Shape> out = new ArrayList<>();
        grid(out, lens, CREAM, 130);
        float sin = (float) Math.sin(Math.toRadians(bearing)), cos = (float) Math.cos(Math.toRadians(bearing));
        float east = distance * sin, north = distance * cos;
        float wave = (time % 1400) / 1400f;
        disc(out, lens, east, north, 0.9f, alpha(RED, 60)); // wide: the direction is approximate
        ring(out, lens, east, north, 0.3f + 0.6f * wave, 0.04f, alpha(CREAM, (int) (230 * (1 - wave))));
        for (float d = 0.9f + 0.6f * (time % 700) / 700f; d < distance - 0.8f; d += 0.6f) {
            chevron(out, lens, sin, cos, d, alpha(RED, 220));
        }
        disc(out, lens, east, north, 0.28f, alpha(INK, 110)); // the pin's shadow
        post(out, lens, east, north, bearing, 0.07f, FLOOR, 2.5f, alpha(CREAM, 70));
        float bob = 0.1f * (float) Math.sin(time / 300.0);
        draw(out, PIN, standing(lens, east, north, FLOOR + 0.45f + bob, time / 10f, 0.65f), lens, 0, 255);
        return out;
    }

    /**
     * Right next to the tag, where no direction can be told: a green fence all round the person
     * and green waves over the floor, beating faster the stronger the signal is.
     */
    static List<Shape> near(Lens lens, float strength, long time) {
        List<Shape> out = new ArrayList<>();
        grid(out, lens, GREEN, 230);
        int beat = (int) (1600 - 1100 * strength);
        rings(out, lens, time, beat, GREEN, 0.09f);
        for (int i = 0; i < 24; i++) {
            float bearing = i * 15;
            float east = 2.2f * (float) Math.sin(Math.toRadians(bearing));
            float north = 2.2f * (float) Math.cos(Math.toRadians(bearing));
            float top = FLOOR + 0.85f + 0.45f * (float) Math.sin(time * 2 * Math.PI / beat + i * 0.8);
            post(out, lens, east, north, bearing, 0.09f, FLOOR, top, alpha(GREEN, 120));
            draw(out, BALL, standing(lens, east, north, top, 0, 0.07f), lens, GREEN, 255);
        }
        return out;
    }

    /**
     * The camera sees the tag's light: a green pin whose point touches it, and a ring closing in on it.
     *
     * @param way direction of the light in the room, length 1
     */
    static List<Shape> target(Lens lens, float[] way, long time) {
        List<Shape> out = new ArrayList<>();
        float[] spot = lens.see(way[0] * 1.6f, way[1] * 1.6f, way[2] * 1.6f);
        if (spot[2] < CUT) return out;
        float closing = 1 - (time % 900) / 900f;
        halo(out, lens, spot, 0.05f + 0.2f * closing, 0.012f, alpha(GREEN, (int) (255 * (1 - closing * 0.7f))));
        halo(out, lens, spot, 0.05f, 0.008f, 0xFFFFFFFF);
        // it comes down from the top of the screen, however the phone is held, so the light stays visible
        float spin = (float) Math.toRadians(time / 6f % 360), sin = (float) Math.sin(spin), cos = (float) Math.cos(spin);
        float size = 0.2f, lift = 0.05f + 0.03f * (float) Math.abs(Math.sin(time / 260.0));
        draw(out, PIN, (x, y, z) -> new float[]{spot[0] + (x * cos + z * sin) * size, spot[1] + lift + y * size,
                spot[2] + (-x * sin + z * cos) * size}, lens, GREEN, 255);
        return out;
    }

    /** Where the light is on the screen, or null if it is behind the camera. */
    static float[] onScreen(Lens lens, float[] way) {
        float[] p = lens.see(way[0], way[1], way[2]);
        if (p[2] < CUT) return null;
        float[] xy = new float[2];
        screen(p, lens, xy, 0);
        return xy;
    }

    /** A ring that always faces the camera. */
    private static void halo(List<Shape> out, Lens lens, float[] middle, float radius, float width, int color) {
        for (int i = 0; i < 36; i++) {
            float[] xy = new float[8];
            for (int c = 0; c < 4; c++) {
                double a = 2 * Math.PI * (i + (c == 1 || c == 2 ? 1 : 0)) / 36;
                float far = radius + (c >= 2 ? width : 0);
                screen(new float[]{middle[0] + far * (float) Math.cos(a), middle[1] + far * (float) Math.sin(a), middle[2]},
                        lens, xy, c);
            }
            out.add(new Shape(xy, color));
        }
    }

    /** The tag is off to one side: an arrow in front of the camera that points the way. */
    static List<Shape> arrow(float turn, long time, float w, float h) {
        List<Shape> out = new ArrayList<>();
        Lens flat = new Lens(new float[9], w, w, h);
        float nudge = 0.18f * (float) Math.sin(time / 220.0);
        Place shadow = moved(front(turn), 0, -0.75f, nudge);
        float[] xy = new float[ARROW.faces[0].length * 2];
        for (int i = 0; i < ARROW.faces[0].length; i++) {
            float[] p = ARROW.points[ARROW.faces[0][i]];
            screen(shadow.at(p[0], 0, p[2]), flat, xy, i);
        }
        out.add(new Shape(xy, alpha(INK, 110)));
        draw(out, ARROW, moved(front(turn), 0, 0, nudge), flat, 0, 255);
        float lower = h * 0.02f; // a little below the middle
        for (Shape shape : out) for (int i = 1; i < shape.xy.length; i += 2) shape.xy[i] += lower;
        return out;
    }

    /** Where to write the tag's name, just above the pin, or null if that is behind the camera. */
    static float[] aboveThePin(Lens lens, float bearing, float distance) {
        float[] p = lens.see(distance * (float) Math.sin(Math.toRadians(bearing)),
                distance * (float) Math.cos(Math.toRadians(bearing)), FLOOR + 1.75f);
        if (p[2] < CUT) return null;
        float[] xy = new float[2];
        screen(p, lens, xy, 0);
        return xy;
    }

    // ------------------------------------------------------------ things on the floor

    /** Metre squares, fading with distance: they show that the floor stays where it is. */
    private static void grid(List<Shape> out, Lens lens, int color, int strength) {
        float half = 0.014f;
        for (int k = -5; k <= 5; k++) {
            for (int s = -5; s < 5; s++) {
                float far = (float) Math.hypot(k, s + 0.5);
                if (far > 5.5f) continue;
                int shade = alpha(color, (int) (strength * (1 - far / 5.5f)));
                polygon(out, lens, new float[][]{{k - half, s, FLOOR}, {k + half, s, FLOOR},
                        {k + half, s + 1, FLOOR}, {k - half, s + 1, FLOOR}}, shade);
                polygon(out, lens, new float[][]{{s, k - half, FLOOR}, {s + 1, k - half, FLOOR},
                        {s + 1, k + half, FLOOR}, {s, k + half, FLOOR}}, shade);
            }
        }
    }

    /** Three waves going out over the floor from the person's feet. */
    private static void rings(List<Shape> out, Lens lens, long time, int beat, int color, float width) {
        for (int i = 0; i < 3; i++) {
            float phase = ((time + i * beat / 3) % beat) / (float) beat;
            ring(out, lens, 0, 0, 0.5f + 3.5f * phase, width, alpha(color, (int) (230 * (1 - phase))));
        }
    }

    private static void ring(List<Shape> out, Lens lens, float east, float north, float radius, float width,
                             int color) {
        int bars = 40;
        for (int i = 0; i < bars; i++) {
            double a = 2 * Math.PI * i / bars, b = 2 * Math.PI * (i + 1) / bars;
            float outer = radius + width;
            polygon(out, lens, new float[][]{
                    {east + radius * (float) Math.cos(a), north + radius * (float) Math.sin(a), FLOOR},
                    {east + outer * (float) Math.cos(a), north + outer * (float) Math.sin(a), FLOOR},
                    {east + outer * (float) Math.cos(b), north + outer * (float) Math.sin(b), FLOOR},
                    {east + radius * (float) Math.cos(b), north + radius * (float) Math.sin(b), FLOOR}}, color);
        }
    }

    private static void disc(List<Shape> out, Lens lens, float east, float north, float radius, int color) {
        float[][] points = new float[24][];
        for (int i = 0; i < points.length; i++) {
            double a = 2 * Math.PI * i / points.length;
            points[i] = new float[]{east + radius * (float) Math.cos(a), north + radius * (float) Math.sin(a), FLOOR};
        }
        polygon(out, lens, points, color);
    }

    /** A "^" lying on the floor, pointing the way. */
    private static void chevron(List<Shape> out, Lens lens, float sin, float cos, float d, int color) {
        float[][] shape = {{0, 0.22f}, {0.3f, -0.08f}, {0.3f, -0.24f}, {0, 0.06f}, {-0.3f, -0.24f}, {-0.3f, -0.08f}};
        float[][] room = new float[shape.length][];
        for (int i = 0; i < shape.length; i++) {
            float side = shape[i][0], along = d + shape[i][1];
            room[i] = new float[]{along * sin + side * cos, along * cos - side * sin, FLOOR};
        }
        polygon(out, lens, room, color);
    }

    /** An upright strip, turned to face the middle of the room. */
    private static void post(List<Shape> out, Lens lens, float east, float north, float bearing, float half,
                             float from, float to, int color) {
        float x = half * (float) Math.cos(Math.toRadians(bearing));
        float y = -half * (float) Math.sin(Math.toRadians(bearing));
        polygon(out, lens, new float[][]{{east - x, north - y, from}, {east + x, north + y, from},
                {east + x, north + y, to}, {east - x, north - y, to}}, color);
    }

    /** A flat shape in the room, with whatever is behind the camera cut off. */
    private static void polygon(List<Shape> out, Lens lens, float[][] room, int color) {
        float[][] seen = new float[room.length][];
        for (int i = 0; i < room.length; i++) seen[i] = lens.see(room[i][0], room[i][1], room[i][2]);
        List<float[]> kept = new ArrayList<>();
        for (int i = 0; i < seen.length; i++) {
            float[] a = seen[i], b = seen[(i + 1) % seen.length];
            if (a[2] >= CUT) kept.add(a);
            if ((a[2] >= CUT) != (b[2] >= CUT)) {
                float t = (CUT - a[2]) / (b[2] - a[2]);
                kept.add(new float[]{a[0] + t * (b[0] - a[0]), a[1] + t * (b[1] - a[1]), CUT});
            }
        }
        if (kept.size() < 3) return;
        float[] xy = new float[kept.size() * 2];
        for (int i = 0; i < kept.size(); i++) screen(kept.get(i), lens, xy, i);
        out.add(new Shape(xy, color));
    }

    // ------------------------------------------------------------ the 3D

    /** In front of the camera, seen from a little above: turned about the upright axis. */
    private static Place front(float yaw) {
        float sin = (float) Math.sin(Math.toRadians(yaw)), cos = (float) Math.cos(Math.toRadians(yaw));
        float down = (float) Math.sin(Math.toRadians(38)), level = (float) Math.cos(Math.toRadians(38));
        return (x, y, z) -> {
            float side = x * cos + z * sin, ahead = -x * sin + z * cos;
            return new float[]{side, y * level + ahead * down, -y * down + ahead * level + 4.2f};
        };
    }

    /** At a fixed spot in the room. */
    private static Place standing(Lens lens, float east, float north, float up, float spin, float scale) {
        float sin = (float) Math.sin(Math.toRadians(spin)), cos = (float) Math.cos(Math.toRadians(spin));
        return (x, y, z) -> lens.see(east + (x * cos + z * sin) * scale, north + (-x * sin + z * cos) * scale,
                up + y * scale);
    }

    private static Place moved(Place place, float dx, float dy, float dz) {
        return (x, y, z) -> place.at(x + dx, y + dy, z + dz);
    }

    private static void screen(float[] p, Lens lens, float[] xy, int i) {
        float depth = Math.max(p[2], CUT / 2);
        xy[2 * i] = lens.cx + lens.focal * p[0] / depth;
        xy[2 * i + 1] = lens.cy - lens.focal * p[1] / depth;
    }

    /**
     * Hides faces turned away, shades the rest by their tilt to the light and paints far to near.
     * tint replaces the red parts of the mesh, unless it is 0.
     */
    private static void draw(List<Shape> out, Mesh mesh, Place place, Lens lens, int tint, int opacity) {
        float[][] camera = new float[mesh.points.length][];
        for (int i = 0; i < camera.length; i++) {
            camera[i] = place.at(mesh.points[i][0], mesh.points[i][1], mesh.points[i][2]);
        }
        List<float[]> order = new ArrayList<>(); // depth, face, light
        for (int f = 0; f < mesh.faces.length; f++) {
            int[] face = mesh.faces[f];
            float[] normal = normal(camera, face);
            float x = 0, y = 0, z = 0;
            boolean behind = false;
            for (int i : face) {
                x += camera[i][0];
                y += camera[i][1];
                z += camera[i][2];
                behind |= camera[i][2] < CUT;
            }
            float length = (float) Math.sqrt(normal[0] * normal[0] + normal[1] * normal[1] + normal[2] * normal[2]);
            if (behind || length == 0 || normal[0] * x + normal[1] * y + normal[2] * z >= 0) continue;
            float towardsLight = (-0.39f * normal[0] + 0.78f * normal[1] - 0.49f * normal[2]) / length;
            order.add(new float[]{z / face.length, f, 0.68f + 0.32f * Math.max(0, towardsLight)});
        }
        order.sort((a, b) -> Float.compare(b[0], a[0]));
        for (float[] item : order) {
            int[] face = mesh.faces[(int) item[1]];
            float[] xy = new float[face.length * 2];
            for (int i = 0; i < face.length; i++) screen(camera[face[i]], lens, xy, i);
            int color = mesh.colors[(int) item[1]];
            if (tint != 0 && color == RED) color = tint;
            out.add(new Shape(xy, alpha(shade(color, item[2]), opacity)));
        }
    }

    /** Newell's method: works for faces that are not triangles, and not convex. */
    static float[] normal(float[][] points, int[] face) {
        float x = 0, y = 0, z = 0;
        for (int i = 0; i < face.length; i++) {
            float[] a = points[face[i]], b = points[face[(i + 1) % face.length]];
            x += (a[1] - b[1]) * (a[2] + b[2]);
            y += (a[2] - b[2]) * (a[0] + b[0]);
            z += (a[0] - b[0]) * (a[1] + b[1]);
        }
        return new float[]{x, y, z};
    }

    private static int mix(int from, int to, float share) {
        int color = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = (from >> shift) & 255, b = (to >> shift) & 255;
            color |= (int) (a + (b - a) * share) << shift;
        }
        return color;
    }

    private static int shade(int color, float light) {
        int r = (int) (((color >> 16) & 255) * light), g = (int) (((color >> 8) & 255) * light);
        int b = (int) ((color & 255) * light);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    private static int alpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | Math.max(0, Math.min(255, alpha)) << 24;
    }
}
