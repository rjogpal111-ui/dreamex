/// Server address the app talks to.
/// Set at build time with --dart-define=API_BASE_URL=https://your-server.
/// Defaults to the live Render server. For a backend on your own computer with the
/// Android emulator, build with --dart-define=API_BASE_URL=http://10.0.2.2:8080.
/// Users can also change it from the gear icon on the login screen.
const String defaultApiBaseUrl = String.fromEnvironment(
  'API_BASE_URL',
  defaultValue: 'https://dreamex-backend.onrender.com',
);
