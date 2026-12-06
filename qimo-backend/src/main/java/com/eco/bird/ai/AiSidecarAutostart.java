package com.eco.bird.ai;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.File;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * 后端启动时顺带拉起本地 AI 侧车（识图 + 对话），做到「启动项目就把 AI 带上」。
 *
 * <p>行为：
 * <ol>
 *   <li>端口已在监听 → 直接跳过，不重复启动；</li>
 *   <li>否则用隐藏窗口执行 {@code scripts/start-ai.ps1 -SkipWait}，脚本自己会判断端口占用；</li>
 *   <li>后台线程轮询 {@code /health}，就绪后写日志，最长等 {@code app.ai.autostart-wait-seconds} 秒。</li>
 * </ol>
 * 整个过程不阻塞 Spring 启动：失败只记 warn，识图/对话降级为「暂时不可用」。
 * 仅在 Windows 生效；非 Windows 或缺少脚本时安静跳过。
 */
@Slf4j
@Order(1)
@Component
public class AiSidecarAutostart implements ApplicationRunner {

    @Value("${app.ai.enabled:true}")
    private boolean enabled;

    @Value("${app.ai.autostart:true}")
    private boolean autostart;

    @Value("${app.ai.autostart-script:}")
    private String scriptOverride;

    @Value("${app.ai.autostart-wait-seconds:150}")
    private int waitSeconds;

    @Value("${app.ai.chat-enabled:true}")
    private boolean chatEnabled;

    @Value("${app.ai.image-base-url:http://127.0.0.1:8000}")
    private String imageBaseUrl;

    @Value("${app.ai.chat-base-url:http://127.0.0.1:8001}")
    private String chatBaseUrl;

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled || !autostart) {
            return;
        }
        if (!System.getProperty("os.name", "").toLowerCase().contains("win")) {
            return;
        }
        Thread worker = new Thread(this::ensureSidecar, "ai-sidecar-autostart");
        worker.setDaemon(true);
        worker.start();
    }

    private void ensureSidecar() {
        List<Endpoint> endpoints = new ArrayList<>();
        endpoints.add(Endpoint.of(imageBaseUrl));
        if (chatEnabled) {
            endpoints.add(Endpoint.of(chatBaseUrl));
        }
        if (endpoints.stream().allMatch(Endpoint::reachable)) {
            log.info("AI 侧车已在运行：{}", endpoints);
            return;
        }

        Path script = resolveScript();
        if (script == null) {
            log.warn("AI 侧车未运行，且未找到 scripts/start-ai.ps1；可用 app.ai.autostart-script 指定路径");
            return;
        }

        File autostartLog = new File("ai-autostart.log").getAbsoluteFile();
        try {
            ProcessBuilder builder = new ProcessBuilder(
                    "powershell.exe",
                    "-NoProfile",
                    "-ExecutionPolicy", "Bypass",
                    "-WindowStyle", "Hidden",
                    "-File", script.toString(),
                    "-SkipWait");
            builder.directory(script.getParent().getParent().toFile());
            builder.redirectErrorStream(true);
            builder.redirectOutput(ProcessBuilder.Redirect.appendTo(autostartLog));
            builder.start();
            log.info("AI 侧车未运行，已后台拉起 {}（日志 {}）", script, autostartLog);
        } catch (Exception exception) {
            log.warn("AI 侧车自动启动失败：{}", exception.getMessage());
            return;
        }

        long deadline = System.currentTimeMillis() + Math.max(30, waitSeconds) * 1000L;
        long nextReport = System.currentTimeMillis() + 15_000L;
        while (System.currentTimeMillis() < deadline) {
            sleep(2000L);
            if (endpoints.stream().allMatch(Endpoint::reachable)) {
                log.info("AI 侧车已就绪：{}", endpoints);
                return;
            }
            if (System.currentTimeMillis() >= nextReport) {
                log.info("AI 侧车启动中（模型加载约 15~25 秒）：{}", endpoints);
                nextReport += 15_000L;
            }
        }
        log.warn("AI 侧车 {} 秒内未就绪，识图/对话暂不可用；详情见 {}",
                waitSeconds, autostartLog);
    }

    /** 依赖运行时目录推导脚本位置，换机器不用改配置；也允许 app.ai.autostart-script 覆盖。 */
    private Path resolveScript() {
        List<Path> candidates = new ArrayList<>();
        if (scriptOverride != null && !scriptOverride.isBlank()) {
            candidates.add(Paths.get(scriptOverride.trim()));
        }
        Path workingDir = Paths.get(System.getProperty("user.dir", "."));
        Path current = workingDir;
        for (int depth = 0; depth < 3 && current != null; depth++) {
            candidates.add(current.resolve("scripts").resolve("start-ai.ps1"));
            current = current.getParent();
        }
        for (Path candidate : candidates) {
            try {
                if (candidate.toFile().isFile()) {
                    return candidate.toAbsolutePath().normalize();
                }
            } catch (Exception ignored) {
                // 非法路径继续试下一个
            }
        }
        return null;
    }

    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    /** 只做 TCP 连通性探测，不依赖业务接口，避免侧车健康检查字段变化时误判。 */
    private static final class Endpoint {
        private final String host;
        private final int port;
        private final String label;

        private Endpoint(String host, int port, String label) {
            this.host = host;
            this.port = port;
            this.label = label;
        }

        private static Endpoint of(String baseUrl) {
            try {
                URI uri = URI.create(baseUrl);
                int port = uri.getPort() > 0 ? uri.getPort() : 80;
                String host = uri.getHost() == null ? "127.0.0.1" : uri.getHost();
                return new Endpoint(host, port, host + ":" + port);
            } catch (Exception exception) {
                return new Endpoint("127.0.0.1", -1, baseUrl);
            }
        }

        private boolean reachable() {
            if (port <= 0) {
                return false;
            }
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress(host, port), 400);
                return true;
            } catch (Exception exception) {
                return false;
            }
        }

        @Override
        public String toString() {
            return label + (reachable() ? "(就绪)" : "(未就绪)");
        }
    }
}
