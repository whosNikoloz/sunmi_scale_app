import 'dart:async';
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:provider/provider.dart';

const _methodChannel = MethodChannel('com.example.sunmi_scale_app/scale');
const _dataEvents = EventChannel('com.example.sunmi_scale_app/scale_stream');
const _logEvents = EventChannel('com.example.sunmi_scale_app/log_stream');

void main() {
  runApp(
    MultiProvider(
      providers: [
        ChangeNotifierProvider(create: (_) => ScaleState()),
        ChangeNotifierProvider(create: (_) => LogState()),
      ],
      child: const ScaleApp(),
    ),
  );
}

class ScaleApp extends StatelessWidget {
  const ScaleApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Sunmi Scale',
      theme: ThemeData(
        brightness: Brightness.dark,
        colorSchemeSeed: const Color(0xFF2563EB),
        useMaterial3: true,
        fontFamily: 'Inter',
      ),
      home: const ScaleHomePage(),
    );
  }
}

class ScaleState extends ChangeNotifier {
  bool serviceConnected = false;
  bool listening = false;

  int net = 0; // grams
  int tare = 0; // grams
  bool isStable = false;

  bool isLightWeight = false;
  bool overload = false;
  bool clearZeroErr = false;
  bool calibrationErr = false;

  String? unitPrice;
  String? totalPrice;
  int unit = 0; // 0:g,1:100g,2:500g,3:kg

  StreamSubscription? _sub;
  StreamSubscription? _logSub;

  Future<void> connect() async {
    try {
      await _methodChannel.invokeMethod('connectService');
      serviceConnected = true;
      notifyListeners();
      startData();
    } catch (e) {
      serviceConnected = false;
      notifyListeners();
      rethrow;
    }
  }

  Future<void> disconnect() async {
    try {
      await _methodChannel.invokeMethod('disconnectService');
    } finally {
      serviceConnected = false;
      listening = false;
      _sub?.cancel();
      notifyListeners();
    }
  }

  Future<void> startData() async {
    if (!serviceConnected) return;
    if (listening) return;
    try {
      _sub = _dataEvents.receiveBroadcastStream().listen((event) {
        if (event is Map) {
          final ev = event['event'];
          if (ev == 'service_connected') {
            serviceConnected = true;
          } else if (ev == 'service_disconnected') {
            serviceConnected = false;
            listening = false;
          } else if (ev == 'data') {
            net = (event['net'] as num?)?.toInt() ?? 0;
            tare = (event['tare'] as num?)?.toInt() ?? 0;
            isStable = (event['isStable'] as bool?) ?? false;
          } else if (ev == 'status') {
            isLightWeight = (event['isLightWeight'] as bool?) ?? false;
            overload = (event['overload'] as bool?) ?? false;
            clearZeroErr = (event['clearZeroErr'] as bool?) ?? false;
            calibrationErr = (event['calibrationErr'] as bool?) ?? false;
          } else if (ev == 'price') {
            unitPrice = event['unitPrice']?.toString();
            totalPrice = event['totalPrice']?.toString();
            unit = (event['unit'] as num?)?.toInt() ?? 0;
          } else if (ev == 'crc_error') {
            // handled in logs
          }
          notifyListeners();
        }
      });
      await _methodChannel.invokeMethod('startData');
      listening = true;
      notifyListeners();
    } catch (e) {
      listening = false;
      notifyListeners();
      rethrow;
    }
  }

  Future<void> stopData() async {
    try {
      await _methodChannel.invokeMethod('stopData');
    } finally {
      listening = false;
      _sub?.cancel();
      notifyListeners();
    }
  }

  Future<void> zero() => _methodChannel.invokeMethod('zero');
  Future<void> tareCmd() => _methodChannel.invokeMethod('tare');
  Future<void> digitalTare(int grams) =>
      _methodChannel.invokeMethod('digitalTare', {'grams': grams});
  Future<void> restart() => _methodChannel.invokeMethod('restart');
  Future<void> setUnitPrice(String v) =>
      _methodChannel.invokeMethod('setUnitPrice', {'unitPrice': v});
  Future<int?> getUnit() async => await _methodChannel.invokeMethod('getUnit');
  Future<void> setUnit(int v) =>
      _methodChannel.invokeMethod('setUnit', {'unit': v});
  Future<String?> getServiceVersion() async =>
      await _methodChannel.invokeMethod('getServiceVersion');
  Future<int?> getFirmwareVersion() async =>
      await _methodChannel.invokeMethod('getFirmwareVersion');
}

class LogState extends ChangeNotifier {
  final List<String> lines = [];
  StreamSubscription? _logSub;

  void start() {
    _logSub ??= _logEvents.receiveBroadcastStream().listen((event) {
      lines.add(event.toString());
      if (lines.length > 500) {
        lines.removeRange(0, lines.length - 500);
      }
      notifyListeners();
    });
  }

  void clear() {
    lines.clear();
    notifyListeners();
  }
}

class ScaleHomePage extends StatefulWidget {
  const ScaleHomePage({super.key});

  @override
  State<ScaleHomePage> createState() => _ScaleHomePageState();
}

class _ScaleHomePageState extends State<ScaleHomePage> {
  final pretareCtrl = TextEditingController();
  final priceCtrl = TextEditingController(text: "0.00");

  @override
  void initState() {
    super.initState();
    context.read<LogState>().start();
  }

  @override
  Widget build(BuildContext context) {
    final state = context.watch<ScaleState>();
    final logs = context.watch<LogState>().lines;

    String kgString(int grams) {
      return (grams / 1000.0).toStringAsFixed(3);
    }

    Widget statusPill(String label, bool ok) {
      return Container(
        padding: const EdgeInsets.symmetric(horizontal: 10, vertical: 6),
        decoration: BoxDecoration(
          color: ok
              ? Colors.green.withOpacity(0.2)
              : Colors.grey.withOpacity(0.2),
          borderRadius: BorderRadius.circular(999),
          border: Border.all(color: ok ? Colors.green : Colors.grey),
        ),
        child: Row(
          mainAxisSize: MainAxisSize.min,
          children: [
            Icon(
              ok ? Icons.check_circle : Icons.radio_button_unchecked,
              size: 16,
            ),
            const SizedBox(width: 6),
            Text(label, style: const TextStyle(fontWeight: FontWeight.w600)),
          ],
        ),
      );
    }

    return Scaffold(
      appBar: AppBar(
        title: const Text('Sunmi Electronic Scale'),
        actions: [
          Padding(
            padding: const EdgeInsets.symmetric(horizontal: 12.0),
            child: Center(
              child: statusPill(
                state.serviceConnected
                    ? "Service Connected"
                    : "Service Disconnected",
                state.serviceConnected,
              ),
            ),
          ),
        ],
      ),
      body: Row(
        children: [
          Expanded(
            flex: 2,
            child: ListView(
              padding: const EdgeInsets.all(16),
              children: [
                Container(
                  padding: const EdgeInsets.all(16),
                  decoration: BoxDecoration(
                    borderRadius: BorderRadius.circular(24),
                    border: Border.all(color: Colors.white10),
                    gradient: const LinearGradient(
                      begin: Alignment.topLeft,
                      end: Alignment.bottomRight,
                      colors: [Color(0xFF0B1220), Color(0xFF0A0F1A)],
                    ),
                  ),
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Wrap(
                        spacing: 8,
                        runSpacing: 8,
                        children: [
                          statusPill("Stable", state.isStable),
                          statusPill("Zero", (state.net + state.tare) == 0),
                          statusPill("Net", state.tare != 0),
                          statusPill("Underload", state.isLightWeight),
                          statusPill("Overload", state.overload),
                          statusPill("Zero Err", state.clearZeroErr),
                          statusPill("Calib Err", state.calibrationErr),
                        ],
                      ),
                      const SizedBox(height: 16),
                      Row(
                        children: [
                          Expanded(
                            child: _metricTile(
                              "NET (kg)",
                              kgString(state.net),
                              emphasis: true,
                            ),
                          ),
                          const SizedBox(width: 12),
                          Expanded(
                            child: _metricTile(
                              "TARE (kg)",
                              kgString(state.tare),
                            ),
                          ),
                        ],
                      ),
                      const SizedBox(height: 12),
                      Row(
                        children: [
                          Expanded(
                            child: _metricTile(
                              "UNIT PRICE",
                              state.unitPrice ?? "0.00",
                            ),
                          ),
                          const SizedBox(width: 12),
                          Expanded(
                            child: _metricTile(
                              "TOTAL",
                              state.totalPrice ?? "0.00",
                            ),
                          ),
                        ],
                      ),
                    ],
                  ),
                ),
                const SizedBox(height: 16),
                Wrap(
                  spacing: 12,
                  runSpacing: 12,
                  children: [
                    _cmdButton(
                      icon: Icons.link,
                      label: "Connect",
                      onTap: state.connect,
                      enabled: !state.serviceConnected,
                    ),
                    _cmdButton(
                      icon: Icons.link_off,
                      label: "Disconnect",
                      onTap: state.disconnect,
                      enabled: state.serviceConnected,
                    ),
                    _cmdButton(
                      icon: Icons.wifi_tethering,
                      label: state.listening ? "Stop Data" : "Start Data",
                      onTap: state.listening ? state.stopData : state.startData,
                      enabled: state.serviceConnected,
                    ),
                    _cmdButton(
                      icon: Icons.exposure_zero,
                      label: "Zero",
                      onTap: state.zero,
                      enabled: state.serviceConnected,
                    ),
                    _cmdButton(
                      icon: Icons.scale,
                      label: "Tare",
                      onTap: state.tareCmd,
                      enabled: state.serviceConnected,
                    ),
                    _pretare(
                      pretareCtrl,
                      (g) => state.digitalTare(g),
                      enabled: state.serviceConnected,
                    ),
                    _unitPicker(state),
                    _priceSetter(
                      priceCtrl,
                      (v) => state.setUnitPrice(v),
                      enabled: state.serviceConnected,
                    ),
                    _cmdButton(
                      icon: Icons.restart_alt,
                      label: "Restart AD",
                      onTap: state.restart,
                      enabled: state.serviceConnected,
                    ),
                  ],
                ),
                const SizedBox(height: 16),
                FutureBuilder<List<String?>>(
                  future: Future.wait([
                    context.read<ScaleState>().getServiceVersion(),
                    context.read<ScaleState>().getFirmwareVersion().then(
                      (v) => v?.toString(),
                    ),
                  ]),
                  builder: (context, snapshot) {
                    final svc = (snapshot.data != null)
                        ? snapshot.data![0] ?? "?"
                        : "?";
                    final fw = (snapshot.data != null)
                        ? snapshot.data![1] ?? "?"
                        : "?";
                    return Row(
                      children: [
                        Expanded(child: _metricTile("Service Version", svc)),
                        const SizedBox(width: 12),
                        Expanded(child: _metricTile("AD Firmware", fw)),
                      ],
                    );
                  },
                ),
              ],
            ),
          ),

          Expanded(
            child: Container(
              padding: const EdgeInsets.all(16),
              decoration: const BoxDecoration(
                border: Border(left: BorderSide(color: Colors.white10)),
              ),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Row(
                    children: [
                      const Text(
                        "Live Logs",
                        style: TextStyle(
                          fontSize: 18,
                          fontWeight: FontWeight.bold,
                        ),
                      ),
                      const Spacer(),
                      IconButton(
                        icon: const Icon(Icons.clear_all),
                        onPressed: () => context.read<LogState>().clear(),
                      ),
                    ],
                  ),
                  const SizedBox(height: 8),
                  Expanded(
                    child: Container(
                      decoration: BoxDecoration(
                        color: const Color(0xFF0B1220),
                        borderRadius: BorderRadius.circular(16),
                        border: Border.all(color: Colors.white10),
                      ),
                      child: ListView.builder(
                        itemCount: logs.length,
                        itemBuilder: (_, i) {
                          return Padding(
                            padding: const EdgeInsets.symmetric(
                              horizontal: 12,
                              vertical: 6,
                            ),
                            child: Text(
                              logs[i],
                              style: const TextStyle(
                                fontFamily: 'monospace',
                                fontSize: 12,
                              ),
                            ),
                          );
                        },
                      ),
                    ),
                  ),
                  const SizedBox(height: 8),
                  const Text(
                    "Tip: If data is not streaming, check 'Service Connected' and watch for CRC or permission messages here.",
                    style: TextStyle(color: Colors.white60),
                  ),
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }

  Widget _metricTile(String label, String value, {bool emphasis = false}) {
    return Container(
      padding: const EdgeInsets.all(16),
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(16),
        border: Border.all(color: Colors.white10),
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            label,
            style: const TextStyle(color: Colors.white70, fontSize: 12),
          ),
          const SizedBox(height: 4),
          Text(
            value,
            style: TextStyle(
              fontSize: emphasis ? 44 : 28,
              fontWeight: emphasis ? FontWeight.w800 : FontWeight.w700,
              letterSpacing: 1.2,
            ),
          ),
        ],
      ),
    );
  }

  Widget _cmdButton({
    required IconData icon,
    required String label,
    required Future<void> Function() onTap,
    bool enabled = true,
  }) {
    return ElevatedButton.icon(
      onPressed: enabled ? () => onTap() : null,
      icon: Icon(icon),
      label: Text(label),
      style: ElevatedButton.styleFrom(
        padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 14),
        shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(14)),
      ),
    );
  }

  Widget _pretare(
    TextEditingController ctrl,
    Future<void> Function(int grams) onSet, {
    bool enabled = true,
  }) {
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        SizedBox(
          width: 120,
          child: TextField(
            controller: ctrl,
            enabled: enabled,
            keyboardType: TextInputType.number,
            decoration: const InputDecoration(
              labelText: "Pre-tare (g)",
              border: OutlineInputBorder(),
              isDense: true,
            ),
          ),
        ),
        const SizedBox(width: 8),
        _cmdButton(
          icon: Icons.save,
          label: "Set",
          onTap: () async {
            final g = int.tryParse(ctrl.text.trim()) ?? 0;
            await onSet(g);
          },
          enabled: enabled,
        ),
      ],
    );
  }

  Widget _unitPicker(ScaleState state) {
    final items = const [
      DropdownMenuItem(value: 0, child: Text("By g (0)")),
      DropdownMenuItem(value: 1, child: Text("By 100g (1)")),
      DropdownMenuItem(value: 2, child: Text("By 500g (2)")),
      DropdownMenuItem(value: 3, child: Text("By kg (3)")),
    ];
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        DropdownButton<int>(
          value: state.unit,
          items: items,
          onChanged: (v) async {
            if (v != null) {
              await state.setUnit(v);
              state.unit = v;
              state.notifyListeners();
            }
          },
        ),
      ],
    );
  }

  Widget _priceSetter(
    TextEditingController ctrl,
    Future<void> Function(String v) onSet, {
    bool enabled = true,
  }) {
    return Row(
      mainAxisSize: MainAxisSize.min,
      children: [
        SizedBox(
          width: 120,
          child: TextField(
            controller: ctrl,
            enabled: enabled,
            keyboardType: const TextInputType.numberWithOptions(decimal: true),
            decoration: const InputDecoration(
              labelText: "Unit Price",
              border: OutlineInputBorder(),
              isDense: true,
            ),
          ),
        ),
        const SizedBox(width: 8),
        _cmdButton(
          icon: Icons.attach_money,
          label: "Apply",
          onTap: () async {
            await onSet(ctrl.text.trim().isEmpty ? "0.00" : ctrl.text.trim());
          },
          enabled: enabled,
        ),
      ],
    );
  }
}
