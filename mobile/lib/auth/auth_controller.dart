import 'package:flutter/foundation.dart';

import '../api/api_client.dart';
import '../models/user.dart';
import '../push/push_service.dart';
import 'key_value_store.dart';

enum AuthStatus { loading, signedOut, signedIn }

/// Remembers who is logged in and tells the screens when that changes.
class AuthController extends ChangeNotifier {
  AuthController({required this.store, required this.api});

  static const _tokenKey = 'auth_token';
  static const _serverKey = 'server_url';

  final KeyValueStore store;
  final ApiClient api;

  AuthStatus status = AuthStatus.loading;
  User? user;
  String? _token;

  /// Why the user was logged out (e.g. the account was suspended), for the login screen.
  String? signedOutMessage;

  String? get token => _token;
  String get serverUrl => api.baseUrl;

  /// Runs at app start: restores the saved server address and login.
  Future<void> start() async {
    final savedServer = await store.read(_serverKey);
    if (savedServer != null && savedServer.isNotEmpty) api.baseUrl = savedServer;

    final savedToken = await store.read(_tokenKey);
    if (savedToken == null) {
      _setStatus(AuthStatus.signedOut);
      return;
    }
    try {
      user = await api.me(savedToken);
      _token = savedToken;
      _setStatus(AuthStatus.signedIn);
      _registerPush();
    } on ApiException catch (e) {
      if (e.statusCode == 401) {
        await store.write(_tokenKey, null);
        signedOutMessage = e.message;
      }
      user = null;
      _setStatus(AuthStatus.signedOut);
    }
  }

  Future<void> login(String email, String password) async {
    await _signIn(await api.login(email: email.trim(), password: password));
  }

  Future<void> register({
    required String email,
    required String username,
    required String password,
    String? displayName,
  }) async {
    await _signIn(await api.register(
      email: email.trim(),
      username: username.trim(),
      password: password,
      displayName: displayName?.trim(),
    ));
  }

  Future<void> updateProfile({String? displayName, String? bio}) async {
    final current = _token;
    if (current == null) return;
    user = await api.updateProfile(current, displayName: displayName, bio: bio);
    notifyListeners();
  }

  /// Confirms the email with the emailed 6-digit code.
  Future<void> verifyEmail(String code) async {
    final current = _token;
    if (current == null) return;
    user = await api.verifyEmail(current, code);
    notifyListeners();
  }

  Future<void> resendVerification() async {
    final current = _token;
    if (current == null) return;
    await api.resendVerification(current);
  }

  /// Re-reads the account, e.g. after the email was confirmed another way.
  Future<void> reloadUser() async {
    final current = _token;
    if (current == null) return;
    try {
      user = await api.me(current);
      notifyListeners();
    } on ApiException catch (e) {
      if (e.statusCode == 401) await _forgetLogin(e.message);
    }
  }

  /// Goes up by one each time the user posts a video, so video lists know to reload.
  int videosVersion = 0;

  void videoPosted() {
    videosVersion++;
    notifyListeners();
  }

  int unreadNotifications = 0;
  int unreadMessages = 0;

  int get unreadTotal => unreadNotifications + unreadMessages;

  /// Asks the server how many unread notifications and messages there are.
  Future<void> refreshUnread() async {
    final current = _token;
    if (current == null) return;
    try {
      final (notifications, messages) = await api.unreadCounts(current);
      if (notifications != unreadNotifications || messages != unreadMessages) {
        unreadNotifications = notifications;
        unreadMessages = messages;
        notifyListeners();
      }
    } on ApiException {
      // A missed badge update is not worth an error message.
    }
  }

  /// Replaces the signed-in user, e.g. after a new profile photo.
  void updateUser(User updated) {
    user = updated;
    notifyListeners();
  }

  Future<void> logout() async {
    final current = _token;
    if (current != null) await PushService.unregister(api, current);
    await store.write(_tokenKey, null);
    _token = null;
    user = null;
    _setStatus(AuthStatus.signedOut);
  }

  Future<void> _forgetLogin(String message) async {
    await store.write(_tokenKey, null);
    _token = null;
    user = null;
    signedOutMessage = message;
    _setStatus(AuthStatus.signedOut);
  }

  Future<void> setServerUrl(String url) async {
    api.baseUrl = url.trim();
    await store.write(_serverKey, api.baseUrl);
    notifyListeners();
  }

  Future<void> _signIn(AuthResult result) async {
    signedOutMessage = null;
    await store.write(_tokenKey, result.token);
    _token = result.token;
    user = result.user;
    _setStatus(AuthStatus.signedIn);
    _registerPush();
  }

  void _registerPush() {
    final current = _token;
    if (current == null) return;
    PushService.register(api, current, onForegroundMessage: refreshUnread);
  }

  void _setStatus(AuthStatus value) {
    status = value;
    notifyListeners();
  }
}
