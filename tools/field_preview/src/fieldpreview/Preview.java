package fieldpreview;

import com.miophas.singularity_iteration.common.client.field.FieldFrame;
import com.miophas.singularity_iteration.common.client.field.FieldMaterial;
import com.miophas.singularity_iteration.common.client.field.FieldMesh;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Shows the coherent field without the game: the page draws with WebGL 2 what the shipped Java classes emit, through the shipped
 * shaders. Arguments: the folder of the repository, the folder for pictures.
 */
public final class Preview {
    private static Path repo, shots;

    public static void main(String[] args) throws Exception {
        repo = Path.of(args[0]).toRealPath();
        shots = Path.of(args[1]);
        Files.createDirectories(shots);
        Scenes scenes = new Scenes(repo.resolve("src/main/resources/assets/mio_icif"));
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 8975), 0);
        server.createContext("/world", x -> send(x, "application/octet-stream", bytes(World.mesh())));
        server.createContext("/scenes", x -> send(x, "application/json", ("[\"" + String.join("\",\"", scenes.names()) + "\"]").getBytes(StandardCharsets.UTF_8)));
        server.createContext("/frame", x -> {
            try {
                send(x, "application/octet-stream", pack(scenes.frame(query(x))));
            } catch (Exception e) {
                e.printStackTrace();
                send(x, "text/plain", new byte[0]);
            }
        });
        server.createContext("/hud", x -> {
            try {
                send(x, "application/octet-stream", HudScenes.pack(query(x)));
            } catch (Exception e) {
                e.printStackTrace();
                send(x, "text/plain", new byte[0]);
            }
        });
        server.createContext("/huds", x -> send(x, "application/json", ("[\"" + String.join("\",\"", HudScenes.NAMES) + "\"]").getBytes(StandardCharsets.UTF_8)));
        server.createContext("/shot", x -> {   // a picture of the page, to look at
            String name = query(x).getOrDefault("name", "shot").replaceAll("[^a-z0-9_-]", "");
            Files.write(shots.resolve(name + ".png"), x.getRequestBody().readAllBytes());
            send(x, "text/plain", "ok".getBytes(StandardCharsets.UTF_8));
        });
        server.createContext("/", Preview::file);
        server.start();
        System.out.println("http://127.0.0.1:8975/tools/field_preview/index.html");
    }

    private static Map<String, String> query(HttpExchange x) {
        Map<String, String> out = new HashMap<>();
        String q = x.getRequestURI().getRawQuery();
        if (q != null) for (String s : q.split("&")) {
            int i = s.indexOf('=');
            if (i > 0) out.put(s.substring(0, i), URLDecoder.decode(s.substring(i + 1), StandardCharsets.UTF_8));
        }
        return out;
    }

    private static void file(HttpExchange x) throws IOException {
        Path p = repo.resolve(x.getRequestURI().getPath().substring(1)).normalize();
        if (!p.startsWith(repo) || !Files.isRegularFile(p)) {
            x.sendResponseHeaders(404, -1);
            x.close();
            return;
        }
        String n = p.toString();
        send(x, n.endsWith(".html") ? "text/html; charset=utf-8" : n.endsWith(".js") ? "text/javascript; charset=utf-8" : n.endsWith(".png") ? "image/png" : "text/plain; charset=utf-8", Files.readAllBytes(p));
    }

    private static void send(HttpExchange x, String type, byte[] body) throws IOException {
        x.getResponseHeaders().set("Content-Type", type);
        x.getResponseHeaders().set("Cache-Control", "no-store");
        x.sendResponseHeaders(200, body.length == 0 ? -1 : body.length);
        x.getResponseBody().write(body);
        x.close();
    }

    private static byte[] bytes(float[] v) {
        ByteBuffer b = ByteBuffer.allocate(v.length * 4).order(ByteOrder.LITTLE_ENDIAN);
        b.asFloatBuffer().put(v);
        return b.array();
    }

    /** Length of the head, the head (JSON), then all floats. */
    private static byte[] pack(Scenes.Shot shot) {
        FieldFrame f = shot.frame();
        StringBuilder s = new StringBuilder("{\"meshes\":[");
        int floats = 0;
        for (FieldMaterial m : FieldMaterial.values()) {
            FieldMesh mesh = f.mesh(m);
            if (m.ordinal() > 0) s.append(',');
            s.append(String.format(Locale.ROOT, "{\"name\":\"%s\",\"vertex\":\"%s\",\"fragment\":\"%s\",\"target\":\"%s\",\"volume\":%b,\"first\":%d,\"count\":%d}",
                m, m.vertex, m.fragment, m.target, m.volume, floats, mesh.vertices()));
            floats += mesh.vertices() * FieldMesh.STRIDE;
        }
        var p = f.post;
        s.append("],\"model\":").append(array(floats, shot.model().length / Mannequin.STRIDE)).append(",\"hits\":").append(floats + shot.model().length);
        s.append(",\"eye\":").append(array(f.eyeX, f.eyeY, f.eyeZ)).append(",\"look\":").append(array(shot.look())).append(",\"up\":").append(array(shot.up()));
        s.append(",\"fov\":").append(shot.fov()).append(",\"time\":").append(f.time).append(",\"note\":\"").append(shot.note()).append('"');
        s.append(",\"optics\":").append(array(p.aberration, p.blue, p.edge, p.pulse)).append(",\"grade\":").append(array(p.red, p.drain, p.bloom, 1));
        s.append(",\"flow\":").append(array(p.flowX, p.flowY, p.flowZ, p.flows() ? 12 : 0)).append(",\"body\":").append(array(p.bodyX, p.bodyY, p.bodyZ, p.bodyReach)).append('}');
        while (s.length() % 4 != 0) s.append(' ');
        byte[] head = s.toString().getBytes(StandardCharsets.UTF_8);
        ByteBuffer b = ByteBuffer.allocate(4 + head.length + (floats + shot.model().length + FieldFrame.IMPACTS * 8) * 4).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(head.length).put(head);
        var v = b.asFloatBuffer();
        for (FieldMaterial m : FieldMaterial.values()) v.put(f.mesh(m).data(), 0, f.mesh(m).vertices() * FieldMesh.STRIDE);
        v.put(shot.model()).put(f.impact).put(f.impactGain);
        return b.array();
    }

    private static String array(double... v) {
        StringBuilder s = new StringBuilder("[");
        for (int i = 0; i < v.length; i++) s.append(i == 0 ? "" : ",").append(v[i]);
        return s.append(']').toString();
    }

    private static String array(float[] v) {
        double[] d = new double[v.length];
        for (int i = 0; i < v.length; i++) d[i] = v[i];
        return array(d);
    }
}
