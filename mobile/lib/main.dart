import 'package:flutter/material.dart';

import 'api/api_client.dart';
import 'auth/auth_controller.dart';
import 'auth/key_value_store.dart';
import 'config.dart';
import 'push/push_service.dart';
import 'screens/home_screen.dart';
import 'screens/login_screen.dart';
import 'screens/verify_email_screen.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  await PushService.init();
  final controller = AuthController(
    store: const SecureKeyValueStore(),
    api: ApiClient(baseUrl: defaultApiBaseUrl),
  );
  controller.start();
  runApp(DreamexApp(controller: controller));
}

class DreamexApp extends StatelessWidget {
  const DreamexApp({super.key, required this.controller});

  final AuthController controller;

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'Dreamex',
      debugShowCheckedModeBanner: false,
      theme: ThemeData(
        useMaterial3: true,
        colorScheme: ColorScheme.fromSeed(
          seedColor: const Color(0xFF7C4DFF),
          brightness: Brightness.dark,
        ),
      ),
      home: ListenableBuilder(
        listenable: controller,
        builder: (context, _) => switch (controller.status) {
          AuthStatus.loading =>
            const Scaffold(body: Center(child: CircularProgressIndicator())),
          AuthStatus.signedOut => LoginScreen(controller: controller),
          AuthStatus.signedIn => controller.user?.emailVerified == false
              ? VerifyEmailScreen(controller: controller)
              : HomeScreen(controller: controller),
        },
      ),
    );
  }
}
