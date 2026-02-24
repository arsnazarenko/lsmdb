package org.itmo.server;

public final class ServerConfig {

    private static final int DEFAULT_PORT = 50051;
    private static final String DEFAULT_DIR = "/tmp/lsmdb";

    private int port = DEFAULT_PORT;
    private String dir = DEFAULT_DIR;

    private ServerConfig() {
    }

    public static ServerConfig defaultConfig() {
        return new ServerConfig();
    }

    public static ServerConfig parseConfig(String[] args) {
        var cfg = new ServerConfig();

        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--port") || args[i].equals("-p")) {
                if (i + 1 < args.length) {
                    cfg.port = Integer.parseInt(args[i + 1]);
                    i++;
                }
            } else if (args[i].equals("--dir") || args[i].equals("-d")) {
                if (i + 1 < args.length) {
                    cfg.dir = args[i + 1];
                    i++;
                }
            }
        }

        String envPort = System.getenv("SERVER_GRPC_PORT");
        if (envPort != null) {
            cfg.port = Integer.parseInt(envPort);
        }

        String envDir = System.getenv("SERVER_DB_DIR");
        if (envDir != null) {
            cfg.dir = envDir;
        }

        return cfg;
    }

    public int getPort() {
        return port;
    }

    public String getDir() {
        return dir;
    }

}
