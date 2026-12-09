import 'dart:convert';

import 'package:http/http.dart' as http;

import '../models/comment.dart';
import '../models/inbox.dart';
import '../models/profile_details.dart';
import '../models/report.dart';
import '../models/upload_ticket.dart';
import '../models/user.dart';
import '../models/video.dart';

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

  /// Emails a 6-digit reset code (if the email has an account).
  Future<void> forgotPassword(String email) async {
    await _request('POST', '/api/auth/forgot-password', body: {'email': email.trim()});
  }

  Future<void> resetPassword(String email, String code, String newPassword) async {
    await _request('POST', '/api/auth/reset-password',
        body: {'email': email.trim(), 'code': code.trim(), 'newPassword': newPassword});
  }

  /// Confirms the email with the 6-digit code sent at sign-up. Returns the updated account.
  Future<User> verifyEmail(String token, String code) async {
    final json = await _send('POST', '/api/users/me/verify-email', token: token, body: {'code': code.trim()});
    return User.fromJson(json);
  }

  /// Emails a new confirmation code (at most one a minute).
  Future<void> resendVerification(String token) async {
    await _request('POST', '/api/users/me/verify-email/resend', token: token);
  }

  /// Moderators only. [open] true: waiting for review, oldest first. False: already dealt with.
  Future<List<Report>> reports(String token, {bool open = true, int page = 0}) async {
    final body = await _request(
        'GET', '/api/admin/reports?status=${open ? 'open' : 'closed'}&page=$page',
        token: token);
    if (body is! List) return const [];
    return body.whereType<Map<String, dynamic>>().map(Report.fromJson).toList(growable: false);
  }

  /// How many reports are waiting for review. Moderators only.
  Future<int> openReportCount(String token) async {
    final json = await _send('GET', '/api/admin/reports/count', token: token);
    return (json['open'] as num?)?.toInt() ?? 0;
  }

  /// [action] is 'dismiss', 'remove-video' or 'ban-user'. Returns the closed report.
  Future<Report> resolveReport(String token, int reportId, String action) async {
    final json = await _send('POST', '/api/admin/reports/$reportId/$action', token: token);
    return Report.fromJson(json);
  }

  Future<void> unban(String token, String username) async {
    await _request('POST', '/api/admin/users/${Uri.encodeComponent(username)}/unban', token: token);
  }

  /// Tells the server this phone's Firebase address, for pop-up notifications.
  Future<void> registerDevice(String token, String deviceToken) async {
    await _request('PUT', '/api/devices', token: token, body: {'token': deviceToken});
  }

  Future<void> removeDevice(String token, String deviceToken) async {
    await _request('POST', '/api/devices/remove', token: token, body: {'token': deviceToken});
  }

  Future<User> me(String token) async {
    final json = await _send('GET', '/api/users/me', token: token);
    return User.fromJson(json);
  }

  /// Fields left null stay unchanged on the server.
  Future<User> updateProfile(String token, {String? displayName, String? bio}) async {
    final json = await _send('PATCH', '/api/users/me', token: token, body: {
      if (displayName != null) 'displayName': displayName,
      if (bio != null) 'bio': bio,
    });
    return User.fromJson(json);
  }

  Future<User> profile(String token, String username) async {
    final json = await _send('GET', '/api/users/${Uri.encodeComponent(username)}',
        token: token);
    return User.fromJson(json);
  }

  /// type is 'video' or 'avatar'.
  Future<UploadTicket> uploadTicket(String token, String type) async {
    final json = await _send('POST', '/api/uploads/ticket?type=$type', token: token);
    return UploadTicket.fromJson(json);
  }

  Future<Video> createVideo(
    String token, {
    required String publicId,
    String? caption,
    double? durationSeconds,
    int? width,
    int? height,
  }) async {
    final json = await _send('POST', '/api/videos', token: token, body: {
      'publicId': publicId,
      if (caption != null && caption.trim().isNotEmpty) 'caption': caption.trim(),
      if (durationSeconds != null) 'durationSeconds': durationSeconds,
      if (width != null) 'width': width,
      if (height != null) 'height': height,
    });
    return Video.fromJson(json);
  }

  /// "For you": videos from everyone, best-ranked first, 20 per page.
  Future<List<Video>> latestVideos(String token, {int page = 0}) async {
    final body = await _request('GET', '/api/videos?sort=top&page=$page', token: token);
    if (body is! List) return const [];
    return body.whereType<Map<String, dynamic>>().map(Video.fromJson).toList(growable: false);
  }

  /// Newest videos from people you follow.
  Future<List<Video>> followingVideos(String token, {int page = 0}) async {
    final body = await _request('GET', '/api/videos/following?page=$page', token: token);
    if (body is! List) return const [];
    return body.whereType<Map<String, dynamic>>().map(Video.fromJson).toList(growable: false);
  }

  /// Counts a view once the video has played for a moment. The server ignores replays and your own videos.
  Future<void> recordView(String token, int videoId) async {
    await _request('POST', '/api/videos/$videoId/view', token: token);
  }

  /// Returns the new like count.
  Future<int> setLiked(String token, int videoId, bool liked) async {
    final json =
        await _send(liked ? 'PUT' : 'DELETE', '/api/videos/$videoId/like', token: token);
    return (json['likeCount'] as num?)?.toInt() ?? 0;
  }

  Future<List<Comment>> comments(String token, int videoId, {int page = 0}) async {
    final body = await _request('GET', '/api/videos/$videoId/comments?page=$page', token: token);
    if (body is! List) return const [];
    return body.whereType<Map<String, dynamic>>().map(Comment.fromJson).toList(growable: false);
  }

  Future<Comment> addComment(String token, int videoId, String text) async {
    final json = await _send('POST', '/api/videos/$videoId/comments',
        token: token, body: {'body': text});
    return Comment.fromJson(json);
  }

  Future<void> deleteComment(String token, int commentId) async {
    await _request('DELETE', '/api/comments/$commentId', token: token);
  }

  Future<ProfileDetails> profileDetails(String token, String username) async {
    final json = await _send('GET', '/api/users/${Uri.encodeComponent(username)}', token: token);
    return ProfileDetails.fromJson(json);
  }

  /// Returns the new follower count.
  Future<int> setFollowing(String token, String username, bool follow) async {
    final json = await _send(follow ? 'PUT' : 'DELETE',
        '/api/users/${Uri.encodeComponent(username)}/follow', token: token);
    return (json['followerCount'] as num?)?.toInt() ?? 0;
  }

  Future<Video> video(String token, int videoId) async {
    final json = await _send('GET', '/api/videos/$videoId', token: token);
    return Video.fromJson(json);
  }

  /// (unread notifications, unread messages)
  Future<(int, int)> unreadCounts(String token) async {
    final json = await _send('GET', '/api/inbox/unread', token: token);
    return (
      (json['notifications'] as num?)?.toInt() ?? 0,
      (json['messages'] as num?)?.toInt() ?? 0,
    );
  }

  Future<List<AppNotification>> notifications(String token, {int page = 0}) async {
    final body = await _request('GET', '/api/notifications?page=$page', token: token);
    if (body is! List) return const [];
    return body.whereType<Map<String, dynamic>>().map(AppNotification.fromJson).toList(growable: false);
  }

  Future<void> markNotificationsRead(String token) async {
    await _request('POST', '/api/notifications/read-all', token: token);
  }

  Future<List<Conversation>> conversations(String token) async {
    final body = await _request('GET', '/api/messages', token: token);
    if (body is! List) return const [];
    return body.whereType<Map<String, dynamic>>().map(Conversation.fromJson).toList(growable: false);
  }

  /// Newest first.
  Future<List<ChatMessage>> chat(String token, String username) async {
    final body = await _request('GET', '/api/messages/${Uri.encodeComponent(username)}', token: token);
    if (body is! List) return const [];
    return body.whereType<Map<String, dynamic>>().map(ChatMessage.fromJson).toList(growable: false);
  }

  Future<ChatMessage> sendMessage(String token, String username, String text) async {
    final json = await _send('POST', '/api/messages/${Uri.encodeComponent(username)}',
        token: token, body: {'body': text});
    return ChatMessage.fromJson(json);
  }

  Future<void> changePassword(String token, String currentPassword, String newPassword) async {
    await _request('POST', '/api/users/me/password',
        token: token, body: {'currentPassword': currentPassword, 'newPassword': newPassword});
  }

  /// Deletes the account and everything in it.
  Future<void> deleteAccount(String token, String password) async {
    await _request('POST', '/api/users/me/delete', token: token, body: {'password': password});
  }

  Future<void> setBlocked(String token, String username, bool blocked) async {
    await _request(blocked ? 'PUT' : 'DELETE', '/api/users/${Uri.encodeComponent(username)}/block',
        token: token);
  }

  Future<void> report(String token, {int? videoId, String? username, required String reason}) async {
    await _request('POST', '/api/reports', token: token, body: {
      if (videoId != null) 'videoId': videoId,
      if (username != null) 'username': username,
      'reason': reason,
    });
  }

  Future<void> deleteVideo(String token, int videoId) async {
    await _request('DELETE', '/api/videos/$videoId', token: token);
  }

  Future<List<Video>> userVideos(String token, String username, {int page = 0}) async {
    final body = await _request(
        'GET', '/api/users/${Uri.encodeComponent(username)}/videos?page=$page',
        token: token);
    if (body is! List) return const [];
    return body.whereType<Map<String, dynamic>>().map(Video.fromJson).toList(growable: false);
  }

  Future<User> setAvatar(String token, String publicId) async {
    final json = await _send('PUT', '/api/users/me/avatar',
        token: token, body: {'publicId': publicId});
    return User.fromJson(json);
  }

  Future<List<User>> searchUsers(String token, String query) async {
    final body = await _request(
        'GET', '/api/users/search?q=${Uri.encodeQueryComponent(query)}',
        token: token);
    if (body is! List) return const [];
    return body
        .whereType<Map<String, dynamic>>()
        .map(User.fromJson)
        .toList(growable: false);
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
    final decoded = await _request(method, path, body: body, token: token);
    return decoded is Map<String, dynamic> ? decoded : <String, dynamic>{};
  }

  /// Sends a request and returns the decoded JSON body (a map, a list or null).
  Future<dynamic> _request(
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

    dynamic decoded;
    if (response.body.isNotEmpty) {
      try {
        decoded = jsonDecode(response.body);
      } on FormatException {
        // Not JSON: fall back to a generic message below.
      }
    }

    if (response.statusCode >= 200 && response.statusCode < 300) return decoded;

    final Map<String, dynamic> json =
        decoded is Map<String, dynamic> ? decoded : <String, dynamic>{};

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
