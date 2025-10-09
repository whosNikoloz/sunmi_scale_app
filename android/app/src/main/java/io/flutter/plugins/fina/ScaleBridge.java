package fina.scale;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.RemoteException;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.HashMap;
import java.util.Map;

import io.flutter.plugin.common.MethodCall;
import io.flutter.plugin.common.MethodChannel;
import com.sunmi.scalelibrary.ScaleManager;
import com.sunmi.scalelibrary.ScaleResult;

public class ScaleBridge implements MethodChannel.MethodCallHandler {

    public interface LogSink {
        void log(String msg);
    }

    public interface DataSink {
        void send(Map<String, Object> map);
    }

    private final Context context;
    private final LogSink logSink;
    private final DataSink dataSink;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ScaleManager scaleManager;

    private boolean isConnected = false;
    private boolean isListening = false;

    public ScaleBridge(@NonNull Context context,
                       @NonNull LogSink logSink,
                       @NonNull DataSink dataSink) {
        this.context = context;
        this.logSink = logSink;
        this.dataSink = dataSink;
        this.scaleManager = ScaleManager.getInstance(context);
    }

    private void log(String msg) {
        Log.d("ScaleBridge", msg);
        logSink.log(msg);
    }

    private void connectService(@NonNull MethodChannel.Result result) {
        try {
            scaleManager.connectService(new ScaleManager.ScaleServiceConnection() {
                @Override
                public void onServiceConnected() {
                    isConnected = true;
                    log("onServiceConnected");
                    mainHandler.post(() -> {
                        Map<String, Object> map = new HashMap<>();
                        map.put("event", "service_connected");
                        dataSink.send(map);
                    });
                }

                @Override
                public void onServiceDisconnect() {
                    isConnected = false;
                    log("onServiceDisconnected");
                    mainHandler.post(() -> {
                        Map<String, Object> map = new HashMap<>();
                        map.put("event", "service_disconnected");
                        dataSink.send(map);
                    });
                }
            });
            result.success(true);
        } catch (Exception e) {
            log("connectService error: " + e.getMessage());
            result.error("CONNECT_ERROR", e.getMessage(), null);
        }
    }

    private void disconnectService(@NonNull MethodChannel.Result result) {
        try {
            scaleManager.disconnectService();
            isConnected = false;
            result.success(true);
        } catch (Exception e) {
            log("disconnectService error: " + e.getMessage());
            result.error("DISCONNECT_ERROR", e.getMessage(), null);
        }
    }

    private void startListening(@NonNull MethodChannel.Result result) {
        if (isListening) { result.success(true); return; }
        try {
            scaleManager.getData(new ScaleResult() {
                @Override
                public void getResult(final int net, final int tare, final boolean isStable) {
                    mainHandler.post(() -> {
                        Map<String, Object> map = new HashMap<>();
                        map.put("event", "data");
                        map.put("net", net);
                        map.put("tare", tare);
                        map.put("isStable", isStable);
                        dataSink.send(map);
                    });
                }

                @Override
                public void getStatus(final boolean isLightWeight,
                                      final boolean overload,
                                      final boolean clearZeroErr,
                                      final boolean calibrationErr) {
                    mainHandler.post(() -> {
                        Map<String, Object> map = new HashMap<>();
                        map.put("event", "status");
                        map.put("isLightWeight", isLightWeight);
                        map.put("overload", overload);
                        map.put("clearZeroErr", clearZeroErr);
                        map.put("calibrationErr", calibrationErr);
                        dataSink.send(map);
                    });
                }

                @Override
                public void getPrice(final int net,
                                     final int tare,
                                     final int unit,
                                     @NonNull final String unitPrice,
                                     @NonNull final String totalPrice,
                                     final boolean isStable,
                                     final boolean isLightWeight) {
                    mainHandler.post(() -> {
                        Map<String, Object> map = new HashMap<>();
                        map.put("event", "price");
                        map.put("net", net);
                        map.put("tare", tare);
                        map.put("unit", unit);
                        map.put("unitPrice", unitPrice);
                        map.put("totalPrice", totalPrice);
                        map.put("isStable", isStable);
                        map.put("isLightWeight", isLightWeight);
                        dataSink.send(map);
                    });
                }

                @Override
                public void error(final int errorCode) {
                    mainHandler.post(() -> {
                        Map<String, Object> map = new HashMap<>();
                        map.put("event", "crc_error");
                        map.put("code", errorCode);
                        dataSink.send(map);
                    });
                }
            });

            isListening = true;
            result.success(true);
        } catch (RemoteException e) {
            log("startListening AIDL error: " + e.getMessage());
            result.error("LISTEN_AIDL_ERROR", e.getMessage(), null);
        } catch (Exception e) {
            log("startListening error: " + e.getMessage());
            result.error("LISTEN_ERROR", e.getMessage(), null);
        }
    }

    private void stopListening(@NonNull MethodChannel.Result result) {
        try {
            scaleManager.cancelGetData();
            isListening = false;
            result.success(true);
        } catch (RemoteException e) {
            log("stopListening AIDL error: " + e.getMessage());
            result.error("CANCEL_AIDL_ERROR", e.getMessage(), null);
        } catch (Exception e) {
            log("stopListening error: " + e.getMessage());
            result.error("CANCEL_ERROR", e.getMessage(), null);
        }
    }

    private void zero(@NonNull MethodChannel.Result result) {
        try {
            scaleManager.zero();
            result.success(true);
        } catch (Exception e) {
            result.error("ZERO_ERROR", e.getMessage(), null);
        }
    }

    private void tare(@NonNull MethodChannel.Result result) {
        try {
            scaleManager.tare();
            result.success(true);
        } catch (Exception e) {
            result.error("TARE_ERROR", e.getMessage(), null);
        }
    }

    private void digitalTare(int grams, @NonNull MethodChannel.Result result) {
        try {
            scaleManager.digitalTare(grams);
            result.success(true);
        } catch (Exception e) {
            result.error("DIGITAL_TARE_ERROR", e.getMessage(), null);
        }
    }

    private void restart(@NonNull MethodChannel.Result result) {
        try {
            scaleManager.restart();
            result.success(true);
        } catch (Exception e) {
            result.error("RESTART_ERROR", e.getMessage(), null);
        }
    }

    private void setUnitPrice(@NonNull String price, @NonNull MethodChannel.Result result) {
        try {
            scaleManager.setUnitPrice(price);
            result.success(true);
        } catch (Exception e) {
            result.error("SET_UNIT_PRICE_ERROR", e.getMessage(), null);
        }
    }

    private void setUnit(int unit, @NonNull MethodChannel.Result result) {
        try {
            scaleManager.setUnit(unit);
            result.success(true);
        } catch (Exception e) {
            result.error("SET_UNIT_ERROR", e.getMessage(), null);
        }
    }

    private void getUnit(@NonNull MethodChannel.Result result) {
        try {
            result.success(scaleManager.getUnit());
        } catch (Exception e) {
            result.error("GET_UNIT_ERROR", e.getMessage(), null);
        }
    }

    private void getUnitPrice(@NonNull MethodChannel.Result result) {
        try {
            result.success(scaleManager.getUnitPrice());
        } catch (Exception e) {
            result.error("GET_UNIT_PRICE_ERROR", e.getMessage(), null);
        }
    }

    private void getServiceVersion(@NonNull MethodChannel.Result result) {
        try {
            result.success(scaleManager.getServiceVersion());
        } catch (Exception e) {
            result.error("GET_SVCVER_ERROR", e.getMessage(), null);
        }
    }

    private void getFirmwareVersion(@NonNull MethodChannel.Result result) {
        try {
            result.success(scaleManager.getFirmwareVersion());
        } catch (Exception e) {
            result.error("GET_FWVER_ERROR", e.getMessage(), null);
        }
    }

    @Override
    public void onMethodCall(@NonNull MethodCall call, @NonNull MethodChannel.Result result) {
        String method = call.method;
        switch (method) {
            case "connectService":
                connectService(result);
                break;
            case "disconnectService":
                disconnectService(result);
                break;
            case "startData":
                startListening(result);
                break;
            case "stopData":
                stopListening(result);
                break;
            case "zero":
                zero(result);
                break;
            case "tare":
                tare(result);
                break;
            case "digitalTare": {
                Integer grams = (Integer) call.argument("grams");
                digitalTare(grams != null ? grams : 0, result);
                break;
            }
            case "restart":
                restart(result);
                break;
            case "setUnitPrice": {
                String price = (String) call.argument("unitPrice");
                setUnitPrice(price != null ? price : "0", result);
                break;
            }
            case "setUnit": {
                Integer unit = (Integer) call.argument("unit");
                setUnit(unit != null ? unit : 0, result);
                break;
            }
            case "getUnit":
                getUnit(result);
                break;
            case "getUnitPrice":
                getUnitPrice(result);
                break;
            case "getServiceVersion":
                getServiceVersion(result);
                break;
            case "getFirmwareVersion":
                getFirmwareVersion(result);
                break;
            default:
                result.notImplemented();
                break;
        }
    }
}
