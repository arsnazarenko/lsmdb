package org.itmo.client;

import java.util.Scanner;
import java.util.concurrent.TimeUnit;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;

import org.itmo.grpc_api.*;

public final class Client {

    public static void main(String[] args) {
        String serverAddress = validateArgs(args);

        ManagedChannel channel = ManagedChannelBuilder.forTarget(serverAddress)
                .usePlaintext()
                .build();

        LsmdbServiceGrpc.LsmdbServiceBlockingStub stub = LsmdbServiceGrpc.newBlockingStub(channel);

        checkConnection(serverAddress, stub);

        Scanner scanner = new Scanner(System.in);

        printWelcome();
        System.out.println("Connected to: " + serverAddress);
        System.out.println();

        try {
            runInteractiveLoop(stub, scanner);
        } catch (Exception e) {
            System.err.println("Error: " + e.getMessage());
            e.printStackTrace();
        } finally {
            shutdown(channel, scanner);
        }
    }

    private static String validateArgs(String[] args) {
        if (args.length != 1) {
            System.err.println("Usage: java Client <server-address>");
            System.err.println("Example: java Client localhost:50051");
            System.exit(1);
        }
        return args[0];
    }

    private static void checkConnection(String serverAddress, LsmdbServiceGrpc.LsmdbServiceBlockingStub stub) {
        try {
            stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                    .get(GetRequest.newBuilder()
                            .setKey(com.google.protobuf.ByteString.copyFrom("ping".getBytes()))
                            .build());
        } catch (io.grpc.StatusRuntimeException e) {
            if (e.getStatus().getCode() == io.grpc.Status.Code.UNAVAILABLE) {
                System.err.println("Error: Cannot connect to server at " + serverAddress);
                System.exit(1);
            }
        } catch (Exception e) {
            System.err.println("Error: Cannot connect to server at " + serverAddress);
            System.exit(1);
        }
    }

    private static void runInteractiveLoop(LsmdbServiceGrpc.LsmdbServiceBlockingStub stub, Scanner scanner) {
        while (scanner.hasNextLine()) {
            System.out.print("> ");
            String line = scanner.nextLine().trim();

            if (line.isEmpty()) {
                continue;
            }

            String[] parts = line.split("\\s+", 3);
            String command = parts[0].toUpperCase();

            handleCommand(stub, command, parts);
            System.out.println();
        }

        System.out.println();
        System.out.println("Goodbye!");
    }

    private static void handleCommand(LsmdbServiceGrpc.LsmdbServiceBlockingStub stub, String command, String[] parts) {
        try {
            switch (command) {
                case "GET":
                    handleGetCommand(stub, parts);
                    break;
                case "PUT":
                    handlePutCommand(stub, parts);
                    break;
                case "DELETE":
                    handleDeleteCommand(stub, parts);
                    break;
                case "COMPACT":
                    handleCompactCommand(stub);
                    break;
                case "HELP":
                case "?":
                    printHelp();
                    break;
                default:
                    System.out.println("Unknown command: " + command);
                    System.out.println("Type 'HELP' for available commands");
            }
        } catch (Exception e) {
            System.err.println("Error: " + e.getMessage());
        }
    }

    private static void handleGetCommand(LsmdbServiceGrpc.LsmdbServiceBlockingStub stub, String[] parts) {
        if (parts.length < 2) {
            System.out.println("Usage: GET <key>");
            return;
        }

        byte[] key = parts[1].getBytes();
        GetRequest getRequest = GetRequest.newBuilder()
                .setKey(com.google.protobuf.ByteString.copyFrom(key))
                .build();
        GetResponse getResponse = stub.get(getRequest);

        if (getResponse.getFound()) {
            System.out.println("Value: " + getResponse.getValue().toStringUtf8());
        } else {
            System.out.println("Key not found");
        }
    }

    private static void handlePutCommand(LsmdbServiceGrpc.LsmdbServiceBlockingStub stub, String[] parts) {
        if (parts.length < 3) {
            System.out.println("Usage: PUT <key> <value>");
            return;
        }

        byte[] putKey = parts[1].getBytes();
        byte[] putValue = parts[2].getBytes();
        PutRequest putRequest = PutRequest.newBuilder()
                .setKey(com.google.protobuf.ByteString.copyFrom(putKey))
                .setValue(com.google.protobuf.ByteString.copyFrom(putValue))
                .build();
        stub.put(putRequest);
        System.out.println("Put successful");
    }

    private static void handleDeleteCommand(LsmdbServiceGrpc.LsmdbServiceBlockingStub stub, String[] parts) {
        if (parts.length < 2) {
            System.out.println("Usage: DELETE <key>");
            return;
        }

        byte[] delKey = parts[1].getBytes();
        DeleteRequest deleteRequest = DeleteRequest.newBuilder()
                .setKey(com.google.protobuf.ByteString.copyFrom(delKey))
                .build();
        stub.delete(deleteRequest);
        System.out.println("Delete successful");
    }

    private static void handleCompactCommand(LsmdbServiceGrpc.LsmdbServiceBlockingStub stub) {
        stub.compact(CompactRequest.newBuilder().build());
        System.out.println("Compact successful");
    }

    private static void shutdown(ManagedChannel channel, Scanner scanner) {
        try {
            channel.shutdown().awaitTermination(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
        scanner.close();
    }

    private static void printWelcome() {
        System.out.println("-------------- LSMDB gRPC Client - TUI --------------");
        System.out.println();
        System.out.println("Available commands:");
        System.out.println("  GET <key>              Get value by key");
        System.out.println("  PUT <key> <value>       Put key-value pair");
        System.out.println("  DELETE <key>            Delete key");
        System.out.println("  COMPACT                 Compact database");
        System.out.println("  HELP                    Show this help");
        System.out.println();
        System.out.println("Press Ctrl+D to exit");
        System.out.println();
    }

    private static void printHelp() {
        System.out.println();
        System.out.println("Available commands:");
        System.out.println("  GET <key>              Get value by key");
        System.out.println("  PUT <key> <value>       Put key-value pair");
        System.out.println("  DELETE <key>            Delete key");
        System.out.println("  COMPACT                 Compact database");
        System.out.println("  HELP                    Show this help");
        System.out.println();
    }
}
