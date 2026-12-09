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

  AuthController signedInController() => newController()
    ..user = const User(
      id: 1,
      email: 'raj@example.com',
      username: 'raj',
      displayName: 'Raj',
      bio: 'Building Dreamex',
    )
    ..status = AuthStatus.signedIn;

  testWidgets('shows the login screen when signed out', (tester) async {
    final controller = newController();
    await controller.start();

    await tester.pumpWidget(DreamexApp(controller: controller));

    expect(find.text('Dreamex'), findsOneWidget);
    expect(find.text('Log in'), findsOneWidget);
    expect(find.text('New here? Create an account'), findsOneWidget);
    expect(find.text('Forgot password?'), findsOneWidget);
  });

  testWidgets('empty login form shows a hint', (tester) async {
    final controller = newController();
    await controller.start();
    await tester.pumpWidget(DreamexApp(controller: controller));

    await tester.tap(find.text('Log in'));
    await tester.pump();

    expect(find.text('Enter your email and password'), findsOneWidget);
  });

  testWidgets('home tab shows the feed, empty at first', (tester) async {
    await tester.pumpWidget(DreamexApp(controller: signedInController()));

    expect(find.textContaining('Tap + to post the first one'), findsOneWidget);
    expect(find.text('For you'), findsOneWidget);
    expect(find.text('Following'), findsOneWidget);
    expect(find.byIcon(Icons.logout), findsOneWidget);
    expect(find.byTooltip('Upload video'), findsOneWidget);
    expect(find.text('Profile'), findsOneWidget);
  });

  testWidgets('following switch changes the empty-feed message', (tester) async {
    await tester.pumpWidget(DreamexApp(controller: signedInController()));

    await tester.tap(find.text('Following'));
    await tester.pumpAndSettle();

    expect(find.textContaining('people you follow'), findsOneWidget);
  });

  testWidgets('profile tab shows name, username, bio and edit button', (tester) async {
    await tester.pumpWidget(DreamexApp(controller: signedInController()));

    await tester.tap(find.text('Profile'));
    await tester.pumpAndSettle();

    expect(find.text('@raj'), findsOneWidget);
    expect(find.text('Building Dreamex'), findsOneWidget);
    expect(find.text('raj@example.com'), findsOneWidget);
    expect(find.text('Edit profile'), findsOneWidget);
    expect(find.text('No videos yet'), findsOneWidget);
    expect(find.byIcon(Icons.camera_alt), findsOneWidget);
  });

  testWidgets('plus button opens the upload screen', (tester) async {
    await tester.pumpWidget(DreamexApp(controller: signedInController()));

    await tester.tap(find.byTooltip('Upload video'));
    await tester.pumpAndSettle();

    expect(find.text('New video'), findsOneWidget);
    expect(find.text('Choose video'), findsOneWidget);
    expect(find.text('Post video'), findsOneWidget);
  });

  testWidgets('edit profile screen is filled with current values', (tester) async {
    await tester.pumpWidget(DreamexApp(controller: signedInController()));

    await tester.tap(find.text('Profile'));
    await tester.pumpAndSettle();
    await tester.tap(find.text('Edit profile'));
    await tester.pumpAndSettle();

    expect(find.widgetWithText(TextField, 'Raj'), findsOneWidget);
    expect(find.widgetWithText(TextField, 'Building Dreamex'), findsOneWidget);
  });

  testWidgets('inbox tab shows activity and messages switch', (tester) async {
    await tester.pumpWidget(DreamexApp(controller: signedInController()));

    await tester.tap(find.text('Inbox'));
    await tester.pumpAndSettle();

    expect(find.text('Activity'), findsOneWidget);
    expect(find.text('Messages'), findsOneWidget);
  });

  testWidgets('settings has change password and delete account', (tester) async {
    await tester.pumpWidget(DreamexApp(controller: signedInController()));

    await tester.tap(find.text('Profile'));
    await tester.pumpAndSettle();
    await tester.tap(find.byTooltip('Settings'));
    await tester.pumpAndSettle();

    expect(find.text('Change password'), findsOneWidget);
    expect(find.text('Delete account'), findsOneWidget);
  });

  testWidgets('search tab starts with a hint', (tester) async {
    await tester.pumpWidget(DreamexApp(controller: signedInController()));

    await tester.tap(find.text('Search'));
    await tester.pumpAndSettle();

    expect(find.text('Find friends on Dreamex'), findsOneWidget);
  });

  testWidgets('an unconfirmed email shows the code screen instead of the feed', (tester) async {
    final controller = newController()
      ..user = const User(id: 1, email: 'raj@example.com', username: 'raj', emailVerified: false)
      ..status = AuthStatus.signedIn;

    await tester.pumpWidget(DreamexApp(controller: controller));

    expect(find.text('Confirm your email'), findsOneWidget);
    expect(find.textContaining('raj@example.com'), findsOneWidget);
    expect(find.text('Send a new code'), findsOneWidget);
    expect(find.text('For you'), findsNothing);
  });
}
