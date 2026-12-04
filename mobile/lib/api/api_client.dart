import 'dart:convert';

import 'package:http/http.dart' as http;

import '../models/user.dart';

/// An error from the server, in the backend's standard ApiError shape.
class ApiException implements Exception {
  ApiException(this.message, {this.statusCode, this.fieldErrors = const {}});

  final String message;
  final int? statusCode;
  final Map<String, String> fieldErrors;

  @override
  String toString() => message;
}

class AuthResult {
  const AuthResult(this.token, this.user);

  final String token;
  final User user;
}

/// Talks to the Dreamex backend.
class ApiClient {
  ApiClient({required this.baseUrl, http.Client? httpClient})
      : _http = httpClient ?? http.Client();

  String baseUrl;
  final http.Client _http;

  Future<AuthResult> register({
    required String email,
    required String username,
    required String password,
    String? displayName,
  }) async {
    final json = await _send('POST', '/api/auth/register', body: {
      'email': email,
      'username': username,
      'password': password,
      if (displayName != null && displayName.isNotEmpty) 'displayName': displayName,
    });
    return _authResult(json);
  }

  Future<AuthResult> login({required String email, required String password}) async {
    final json = await _send('POST', '/api/auth/login',
        body: {'email': email, 'password': password});
    return _authResult(json);
  }

  Future<User> me(String token) async {
    final json = await _send('GET', '/api/users/me', token: token);
    return User.fromJson(json);
  }

  AuthResult _authResult(Map<String, dynamic> json) => AuthResult(
        json['accessToken'] as String,
        User.fromJson(json['user'] as Map<String, dynamic>),
      );

  Uri _uri(String path) {
    final base = baseUrl.trim().replaceAll(RegExp(r'/+$'), '');
    return Uri.parse('$base$path');
  }

  Future<Map<String, dynamic>> _send(
    String method,
    String path, {
    Map<String, dynamic>? body,
    String? token,
  }) async {
    final http.Response response;
    try {
      final request = http.Request(method, _uri(path))
        ..headers.addAll({
          'Content-Type': 'application/json',
          'Accept': 'application/json',
          if (token != null) 'Authorization': 'Bearer $token',
        });
      if (body != null) request.body = jsonEncode(body);
      // Long timeout: the free server can take about a minute to wake up.
      final streamed = await _http.send(request).timeout(const Duration(seconds: 90));
      response = await http.Response.fromStream(streamed);
    } on Exception {
      throw ApiException(
          'Cannot reach the server. Check your internet and the server address.');
    }

    Map<String, dynamic> json = {};
    if (response.body.isNotEmpty) {
      try {
        final decoded = jsonDecode(response.body);
        if (decoded is Map<String, dynamic>) json = decoded;
      } on FormatException {
        // Not JSON: keep the empty map and fall back to a generic message.
      }
    }

    if (response.statusCode >= 200 && response.statusCode < 300) return json;

    final fieldErrors = <String, String>{};
    final raw = json['fieldErrors'];
    if (raw is Map) {
      raw.forEach((key, value) => fieldErrors['$key'] = '$value');
    }
    final message = json['message'];
    throw ApiException(
      message is String ? message : 'Something went wrong (${response.statusCode})',
      statusCode: response.statusCode,
      fieldErrors: fieldErrors,
    );
  }
}
