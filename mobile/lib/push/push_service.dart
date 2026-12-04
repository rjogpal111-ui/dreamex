import 'dart:async';

import 'package:firebase_core/firebase_core.dart';
import 'package:firebase_messaging/firebase_messaging.dart';

import '../api/api_client.dart';

/// Phone pop-up notifications through Firebase.
/// Stays off (does nothing) if Firebase is not set up in this build.
class PushService {
  PushService._();

  static bool _available = false;
  static StreamSubscription<String>? _refresh;
  static StreamSubscription<RemoteMessage>? _foreground;

  static bool get available => _available;

  /// Call once at app start.
  static Future<void> init() async {
    try {
      await Firebase.initializeApp();
      _available = true;
    } catch (_) {
      _available = false;
    }
  }

  /// After login: ask permission, then send this phone's address to our server.
  /// [onForegroundMessage] runs when a notification arrives while the app is open.
  static Future<void> register(ApiClient api, String authToken, {void Function()? onForegroundMessage}) async {
    if (!_available) return;
    try {
      final messaging = FirebaseMessaging.instance;
      await messaging.requestPermission();
      final deviceToken = await messaging.getToken();
      if (deviceToken != null) await api.registerDevice(authToken, deviceToken);
      await _refresh?.cancel();
      _refresh = messaging.onTokenRefresh.listen((fresh) => api.registerDevice(authToken, fresh));
      await _foreground?.cancel();
      _foreground = FirebaseMessaging.onMessage.listen((_) => onForegroundMessage?.call());
    } catch (_) {
      // Notifications are a bonus; the app works without them.
    }
  }

  /// Before logout: stop notifications for this phone.
  static Future<void> unregister(ApiClient api, String authToken) async {
    if (!_available) return;
    try {
      await _refresh?.cancel();
      await _foreground?.cancel();
      final deviceToken = await FirebaseMessaging.instance.getToken();
      if (deviceToken != null) await api.removeDevice(authToken, deviceToken);
      await FirebaseMessaging.instance.deleteToken();
    } catch (_) {}
  }
}
