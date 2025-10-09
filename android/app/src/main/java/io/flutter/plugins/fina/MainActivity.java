package com.example.sunmi_scale_app;

import androidx.annotation.NonNull;

import java.util.Map;

import io.flutter.embedding.android.FlutterActivity;
import io.flutter.embedding.engine.FlutterEngine;
import io.flutter.plugin.common.EventChannel;
import io.flutter.plugin.common.MethodChannel;

public class MainActivity extends FlutterActivity {
    private static final String METHOD_CHANNEL_NAME = "com.example.sunmi_scale_app/scale";
    private static final String DATA_EVENT_CHANNEL_NAME = "com.example.sunmi_scale_app/scale_stream";
    private static final String LOG_EVENT_CHANNEL_NAME  = "com.example.sunmi_scale_app/log_stream";

    private EventChannel.EventSink logEventsSink;
    private EventChannel.EventSink dataEventsSink;

    @Override
    public void configureFlutterEngine(@NonNull FlutterEngine flutterEngine) {
        super.configureFlutterEngine(flutterEngine);

        ScaleBridge bridge = new ScaleBridge(
                this,
                new ScaleBridge.LogSink() {
                    @Override
                    public void log(String msg) {
                        if (logEventsSink != null) logEventsSink.success(msg);
                    }
                },
                new ScaleBridge.DataSink() {
                    @Override
                    public void send(Map<String, Object> map) {
                        if (dataEventsSink != null) dataEventsSink.success(map);
                    }
                }
        );

        new MethodChannel(flutterEngine.getDartExecutor().getBinaryMessenger(), METHOD_CHANNEL_NAME)
                .setMethodCallHandler(bridge);

        new EventChannel(flutterEngine.getDartExecutor().getBinaryMessenger(), DATA_EVENT_CHANNEL_NAME)
                .setStreamHandler(new EventChannel.StreamHandler() {
                    @Override
                    public void onListen(Object arguments, EventChannel.EventSink events) {
                        dataEventsSink = events;
                    }

                    @Override
                    public void onCancel(Object arguments) {
                        dataEventsSink = null;
                    }
                });

        new EventChannel(flutterEngine.getDartExecutor().getBinaryMessenger(), LOG_EVENT_CHANNEL_NAME)
                .setStreamHandler(new EventChannel.StreamHandler() {
                    @Override
                    public void onListen(Object arguments, EventChannel.EventSink events) {
                        logEventsSink = events;
                    }

                    @Override
                    public void onCancel(Object arguments) {
                        logEventsSink = null;
                    }
                });
    }
}
