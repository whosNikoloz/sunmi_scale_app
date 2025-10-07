package com.example.sunmi_scale_app

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.RemoteException
import android.util.Log
import io.flutter.plugin.common.MethodCall
import io.flutter.plugin.common.MethodChannel
import com.sunmi.scalelibrary.ScaleManager
import com.sunmi.scalelibrary.ScaleResult

class ScaleBridge(
    private val context: Context,
    private val logSink: (String) -> Unit,
    private val dataSink: (Map<String, Any?>) -> Unit
) : MethodChannel.MethodCallHandler {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val scaleManager: ScaleManager by lazy { ScaleManager.getInstance(context) }

    private var isConnected = false
    private var isListening = false

    private fun log(msg: String) {
        Log.d("ScaleBridge", msg)
        logSink(msg)
    }

    private fun connectService(result: MethodChannel.Result) {
        try {
            scaleManager.connectService(object : ScaleManager.ScaleServiceConnection {
                override fun onServiceConnected() {
                    isConnected = true
                    log("onServiceConnected")
                    mainHandler.post { dataSink(mapOf("event" to "service_connected")) }
                }
                override fun onServiceDisconnect() {
                    isConnected = false
                    log("onServiceDisconnected")
                    mainHandler.post { dataSink(mapOf("event" to "service_disconnected")) }
                }
            })
            result.success(true)
        } catch (e: Exception) {
            log("connectService error: ${e.message}")
            result.error("CONNECT_ERROR", e.message, null)
        }
    }

    private fun disconnectService(result: MethodChannel.Result) {
        try {
            scaleManager.disconnectService()
            isConnected = false
            result.success(true)
        } catch (e: Exception) {
            log("disconnectService error: ${e.message}")
            result.error("DISCONNECT_ERROR", e.message, null)
        }
    }

    private fun startListening(result: MethodChannel.Result) {
        if (isListening) { result.success(true); return }
        try {
            scaleManager.getData(object : ScaleResult() {
                override fun getResult(net: Int, tare: Int, isStable: Boolean) {
                    mainHandler.post {
                        dataSink(
                            mapOf(
                                "event" to "data",
                                "net" to net,
                                "tare" to tare,
                                "isStable" to isStable
                            )
                        )
                    }
                }

                override fun getStatus(
                    isLightWeight: Boolean,
                    overload: Boolean,
                    clearZeroErr: Boolean,
                    calibrationErr: Boolean
                ) {
                    mainHandler.post {
                        dataSink(
                            mapOf(
                                "event" to "status",
                                "isLightWeight" to isLightWeight,
                                "overload" to overload,
                                "clearZeroErr" to clearZeroErr,
                                "calibrationErr" to calibrationErr
                            )
                        )
                    }
                }

                override fun getPrice(
                    net: Int,
                    tare: Int,
                    unit: Int,
                    unitPrice: String,
                    totalPrice: String,
                    isStable: Boolean,
                    isLightWeight: Boolean
                ) {
                    mainHandler.post {
                        dataSink(
                            mapOf(
                                "event" to "price",
                                "net" to net,
                                "tare" to tare,
                                "unit" to unit,
                                "unitPrice" to unitPrice,
                                "totalPrice" to totalPrice,
                                "isStable" to isStable,
                                "isLightWeight" to isLightWeight
                            )
                        )
                    }
                }

                override fun error(errorCode: Int) {
                    mainHandler.post {
                        dataSink(mapOf("event" to "crc_error", "code" to errorCode))
                    }
                }
            })
            isListening = true
            result.success(true)
        } catch (e: RemoteException) {
            log("startListening AIDL error: ${e.message}")
            result.error("LISTEN_AIDL_ERROR", e.message, null)
        } catch (e: Exception) {
            log("startListening error: ${e.message}")
            result.error("LISTEN_ERROR", e.message, null)
        }
    }

    private fun stopListening(result: MethodChannel.Result) {
        try {
            scaleManager.cancelGetData()
            isListening = false
            result.success(true)
        } catch (e: RemoteException) {
            log("stopListening AIDL error: ${e.message}")
            result.error("CANCEL_AIDL_ERROR", e.message, null)
        } catch (e: Exception) {
            log("stopListening error: ${e.message}")
            result.error("CANCEL_ERROR", e.message, null)
        }
    }

    private fun zero(result: MethodChannel.Result) = runCatching {
        scaleManager.zero(); result.success(true)
    }.onFailure { result.error("ZERO_ERROR", it.message, null) }

    private fun tare(result: MethodChannel.Result) = runCatching {
        scaleManager.tare(); result.success(true)
    }.onFailure { result.error("TARE_ERROR", it.message, null) }

    private fun digitalTare(grams: Int, result: MethodChannel.Result) = runCatching {
        scaleManager.digitalTare(grams); result.success(true)
    }.onFailure { result.error("DIGITAL_TARE_ERROR", it.message, null) }

    private fun restart(result: MethodChannel.Result) = runCatching {
        scaleManager.restart(); result.success(true)
    }.onFailure { result.error("RESTART_ERROR", it.message, null) }

    private fun setUnitPrice(price: String, result: MethodChannel.Result) = runCatching {
        scaleManager.setUnitPrice(price); result.success(true)
    }.onFailure { result.error("SET_UNIT_PRICE_ERROR", it.message, null) }

    private fun setUnit(unit: Int, result: MethodChannel.Result) = runCatching {
        scaleManager.setUnit(unit); result.success(true)
    }.onFailure { result.error("SET_UNIT_ERROR", it.message, null) }

    private fun getUnit(result: MethodChannel.Result) = runCatching {
        result.success(scaleManager.getUnit())   // method form to avoid property mismatch
    }.onFailure { result.error("GET_UNIT_ERROR", it.message, null) }

    private fun getUnitPrice(result: MethodChannel.Result) = runCatching {
        result.success(scaleManager.getUnitPrice())
    }.onFailure { result.error("GET_UNIT_PRICE_ERROR", it.message, null) }

    private fun getServiceVersion(result: MethodChannel.Result) = runCatching {
        result.success(scaleManager.getServiceVersion())
    }.onFailure { result.error("GET_SVCVER_ERROR", it.message, null) }

    private fun getFirmwareVersion(result: MethodChannel.Result) = runCatching {
        result.success(scaleManager.getFirmwareVersion())
    }.onFailure { result.error("GET_FWVER_ERROR", it.message, null) }

    override fun onMethodCall(call: MethodCall, result: MethodChannel.Result) {
        when (call.method) {
            "connectService"    -> connectService(result)
            "disconnectService" -> disconnectService(result)
            "startData"         -> startListening(result)
            "stopData"          -> stopListening(result)
            "zero"              -> zero(result)
            "tare"              -> tare(result)
            "digitalTare"       -> digitalTare(call.argument<Int>("grams") ?: 0, result)
            "restart"           -> restart(result)
            "setUnitPrice"      -> setUnitPrice(call.argument<String>("unitPrice") ?: "0", result)
            "setUnit"           -> setUnit(call.argument<Int>("unit") ?: 0, result)
            "getUnit"           -> getUnit(result)
            "getUnitPrice"      -> getUnitPrice(result)
            "getServiceVersion" -> getServiceVersion(result)
            "getFirmwareVersion"-> getFirmwareVersion(result)
            else                -> result.notImplemented()
        }
    }
}
