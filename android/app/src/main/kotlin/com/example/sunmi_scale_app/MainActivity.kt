package com.example.sunmi_scale_app

import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.EventChannel
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {
    private val methodChannelName = "com.example.sunmi_scale_app/scale"
    private val dataEventChannelName = "com.example.sunmi_scale_app/scale_stream"
    private val logEventChannelName  = "com.example.sunmi_scale_app/log_stream"

    private var logEventsSink: EventChannel.EventSink? = null
    private var dataEventsSink: EventChannel.EventSink? = null

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)

        val bridge = ScaleBridge(
            this,
            logSink  = { log -> logEventsSink?.success(log) },
            dataSink = { map -> dataEventsSink?.success(map) }
        )

        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, methodChannelName)
            .setMethodCallHandler(bridge)

        EventChannel(flutterEngine.dartExecutor.binaryMessenger, dataEventChannelName)
            .setStreamHandler(object : EventChannel.StreamHandler {
                override fun onListen(arguments: Any?, events: EventChannel.EventSink?) {
                    dataEventsSink = events
                }
                override fun onCancel(arguments: Any?) {
                    dataEventsSink = null
                }
            })

        EventChannel(flutterEngine.dartExecutor.binaryMessenger, logEventChannelName)
            .setStreamHandler(object : EventChannel.StreamHandler {
                override fun onListen(arguments: Any?, events: EventChannel.EventSink?) {
                    logEventsSink = events
                }
                override fun onCancel(arguments: Any?) {
                    logEventsSink = null
                }
            })
    }
}
