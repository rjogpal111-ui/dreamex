/// Server address the app talks to.
/// Set at build time with --dart-define=API_BASE_URL=https://your-server.
/// 10.0.2.2 is "this computer" as seen from the Android emulator.
/// Users can also change it from the gear icon on the login screen.
const String defaultApiBaseUrl = String.fromEnvironment(
  'API_BASE_URL',
  defaultValue: 'http://10.0.2.2:8080',
);
