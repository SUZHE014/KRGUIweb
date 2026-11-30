package cn.kerong.krguiweb.util;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.util.HashSet;
import java.util.Set;

/** 端口探测工具：为内部 HTTP / MC 目标端口寻找空闲端口。 */
public final class PortFinder {

    private PortFinder() {
    }

    public static int findFreePort(int start, int count, int... exclude) {
        Set<Integer> excluded = new HashSet<>();
        if (exclude != null) {
            for (int value : exclude) {
                excluded.add(value);
            }
        }
        for (int i = 1; i <= count; i++) {
            int candidate = start + i;
            if (candidate < 1 || candidate > 65535) {
                continue;
            }
            if (excluded.contains(candidate)) {
                continue;
            }
            if (isFree(candidate)) {
                return candidate;
            }
        }
        return ephemeral();
    }

    public static int ephemeral() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            return -1;
        }
    }

    public static boolean isFree(int port) {
        try (ServerSocket socket = new ServerSocket()) {
            socket.setReuseAddress(false);
            socket.bind(new InetSocketAddress("127.0.0.1", port));
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
