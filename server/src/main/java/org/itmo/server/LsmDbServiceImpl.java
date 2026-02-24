package org.itmo.server;

import io.grpc.stub.StreamObserver;

import org.itmo.grpc_api.*;
import org.itmo.lsmdb.LsmDb;

public final class LsmDbServiceImpl extends LsmdbServiceGrpc.LsmdbServiceImplBase {

    private LsmDb db;

    public LsmDbServiceImpl(LsmDb db) {
        this.db = db;
    }

    @Override
    public void get(GetRequest request, StreamObserver<GetResponse> responseObserver) {
        byte[] value = db.get(request.getKey().toByteArray());
        GetResponse.Builder responseBuilder = GetResponse.newBuilder();
        if (value != null) {
            responseBuilder.setFound(true).setValue(com.google.protobuf.ByteString.copyFrom(value));
        } else {
            responseBuilder.setFound(false);
        }
        responseObserver.onNext(responseBuilder.build());
        responseObserver.onCompleted();
    }

    @Override
    public void put(PutRequest request, StreamObserver<PutResponse> responseObserver) {
        db.put(request.getKey().toByteArray(), request.getValue().toByteArray());
        responseObserver.onNext(PutResponse.newBuilder().build());
        responseObserver.onCompleted();
    }

    @Override
    public void delete(DeleteRequest request, StreamObserver<DeleteResponse> responseObserver) {
        db.delete(request.getKey().toByteArray());
        responseObserver.onNext(DeleteResponse.newBuilder().build());
        responseObserver.onCompleted();
    }

    @Override
    public void compact(CompactRequest request, StreamObserver<CompactResponse> responseObserver) {
        db.compact();
        responseObserver.onNext(CompactResponse.newBuilder().build());
        responseObserver.onCompleted();
    }
}
