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
}

class SocketLikeException implements Exception {
  const SocketLikeException();
}
