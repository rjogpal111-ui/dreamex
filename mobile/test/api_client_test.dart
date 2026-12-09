import 'dart:convert';

import 'package:dreamex/api/api_client.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:http/http.dart' as http;
import 'package:http/testing.dart';

void main() {
  const userJson = {
    'id': 7,
    'email': 'raj@example.com',
    'username': 'raj',
    'displayName': 'Raj',
  };

  test('login returns token and user', () async {
    final client = ApiClient(
      baseUrl: 'http://server/',
      httpClient: MockClient((request) async {
        expect(request.url.toString(), 'http://server/api/auth/login');
        expect(jsonDecode(request.body)['email'], 'raj@example.com');
        return http.Response(
            jsonEncode({'accessToken': 'abc', 'tokenType': 'Bearer', 'user': userJson}),
            200);
      }),
    );

    final result = await client.login(email: 'raj@example.com', password: 'secret123');

    expect(result.token, 'abc');
    expect(result.user.username, 'raj');
    expect(result.user.name, 'Raj');
  });

  test('server errors become ApiException with field errors', () async {
    final client = ApiClient(
      baseUrl: 'http://server',
      httpClient: MockClient((_) async => http.Response(
          jsonEncode({
            'status': 400,
            'message': 'Some fields are invalid',
            'fieldErrors': {'email': 'must be a well-formed email address'},
          }),
          400)),
    );

    expect(
      () => client.register(email: 'x', username: 'raj', password: 'p'),
      throwsA(isA<ApiException>()
          .having((e) => e.statusCode, 'statusCode', 400)
          .having((e) => e.message, 'message', 'Some fields are invalid')
          .having((e) => e.fieldErrors['email'], 'email error', isNotNull)),
    );
  });

  test('me sends the token', () async {
    final client = ApiClient(
      baseUrl: 'http://server',
      httpClient: MockClient((request) async {
        expect(request.headers['Authorization'], 'Bearer tok');
        return http.Response(jsonEncode(userJson), 200);
      }),
    );

    final user = await client.me('tok');
    expect(user.id, 7);
  });

  test('network failure gives a friendly message', () async {
    final client = ApiClient(
      baseUrl: 'http://server',
      httpClient: MockClient((_) async => throw const SocketLikeException()),
    );

    expect(
      () => client.login(email: 'a@b.com', password: 'secret123'),
      throwsA(isA<ApiException>().having(
          (e) => e.message, 'message', contains('Cannot reach the server'))),
    );
  });

  test('verifyEmail sends the code and returns the confirmed account', () async {
    final client = ApiClient(
      baseUrl: 'http://server',
      httpClient: MockClient((request) async {
        expect(request.url.path, '/api/users/me/verify-email');
        expect(request.headers['Authorization'], 'Bearer abc');
        expect(jsonDecode(request.body)['code'], '123456');
        return http.Response(jsonEncode({...userJson, 'emailVerified': true, 'admin': true}), 200);
      }),
    );

    final user = await client.verifyEmail('abc', ' 123456 ');

    expect(user.emailVerified, isTrue);
    expect(user.isAdmin, isTrue);
  });

  test('older servers without the new fields count as confirmed, not admin', () {
    final client = ApiClient(
      baseUrl: 'http://server',
      httpClient: MockClient((_) async => http.Response(jsonEncode(userJson), 200)),
    );
    expect(client.me('abc').then((u) => (u.emailVerified, u.isAdmin)), completion((true, false)));
  });

  test('reports are read with the video and the reported person', () async {
    final client = ApiClient(
      baseUrl: 'http://server',
      httpClient: MockClient((request) async {
        expect(request.url.path, '/api/admin/reports');
        expect(request.url.queryParameters['status'], 'closed');
        return http.Response(
            jsonEncode([
              {
                'id': 3,
                'reason': 'Spam',
                'status': 'RESOLVED',
                'action': 'USER_BANNED',
                'createdAt': '2026-12-01T10:00:00',
                'reporterUsername': 'ana',
                'video': {'id': 9, 'videoUrl': 'http://v', 'thumbnailUrl': 'http://t', 'caption': 'hi'},
                'reportedUser': {'id': 5, 'username': 'troll', 'banned': true},
                'reportsOnTarget': 4,
              }
            ]),
            200);
      }),
    );

    final reports = await client.reports('abc', open: false);

    expect(reports.single.actionText, 'User banned');
    expect(reports.single.isOpen, isFalse);
    expect(reports.single.video!.toVideo(reports.single.reportedUser!.toUser()).author.username, 'troll');
    expect(reports.single.reportedUser!.banned, isTrue);
    expect(reports.single.reportsOnTarget, 4);
  });

  test('the For you feed asks for ranked videos and reads view counts', () async {
    final client = ApiClient(
      baseUrl: 'http://server',
      httpClient: MockClient((request) async {
        expect(request.url.path, '/api/videos');
        expect(request.url.queryParameters['sort'], 'top');
        return http.Response(
            jsonEncode([
              {'id': 1, 'videoUrl': 'http://v', 'thumbnailUrl': 'http://t', 'author': userJson, 'viewCount': 1234},
            ]),
            200);
      }),
    );

    final videos = await client.latestVideos('abc');

    expect(videos.single.viewCount, 1234);
  });

  test('recordView posts to the video', () async {
    final client = ApiClient(
      baseUrl: 'http://server',
      httpClient: MockClient((request) async {
        expect(request.method, 'POST');
        expect(request.url.path, '/api/videos/42/view');
        return http.Response('', 204);
      }),
    );

    await client.recordView('abc', 42);
  });
}

class SocketLikeException implements Exception {
  const SocketLikeException();
}
