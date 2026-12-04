import 'package:dreamex/api/api_client.dart';
import 'package:dreamex/auth/auth_controller.dart';
import 'package:dreamex/auth/key_value_store.dart';
import 'package:dreamex/main.dart';
import 'package:dreamex/models/user.dart';
import 'package:flutter/material.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  AuthController newController() => AuthController(
        store: MemoryKeyValueStore(),
        api: ApiClient(baseUrl: 'http://server'),
      );

  testWidgets('shows the login screen when signed out', (tester) async {
    final controller = newController();
    await controller.start();

    await tester.pumpWidget(DreamexApp(controller: controller));

    expect(find.text('Dreamex'), findsOneWidget);
    expect(find.text('Log in'), findsOneWidget);
    expect(find.text('New here? Create an account'), findsOneWidget);
  });

  testWidgets('empty login form shows a hint', (tester) async {
    final controller = newController();
    await controller.start();
    await tester.pumpWidget(DreamexApp(controller: controller));

    await tester.tap(find.text('Log in'));
    await tester.pump();

    expect(find.text('Enter your email and password'), findsOneWidget);
  });

  testWidgets('shows the home screen when signed in', (tester) async {
    final controller = newController()
      ..user = const User(id: 1, email: 'raj@example.com', username: 'raj', displayName: 'Raj')
      ..status = AuthStatus.signedIn;

    await tester.pumpWidget(DreamexApp(controller: controller));

    expect(find.text('Welcome, Raj'), findsOneWidget);
    expect(find.text('@raj'), findsOneWidget);
    expect(find.byIcon(Icons.logout), findsOneWidget);
  });
}
