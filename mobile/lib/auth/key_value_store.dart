import 'package:flutter_secure_storage/flutter_secure_storage.dart';

/// Small saved settings: the login token and the server address.
abstract class KeyValueStore {
  Future<String?> read(String key);

  /// Writing null deletes the key.
  Future<void> write(String key, String? value);
}

/// Saves in the phone's encrypted storage, so the token is not readable by other apps.
class SecureKeyValueStore implements KeyValueStore {
  const SecureKeyValueStore();

  static const _storage = FlutterSecureStorage();

  @override
  Future<String?> read(String key) => _storage.read(key: key);

  @override
  Future<void> write(String key, String? value) => value == null
      ? _storage.delete(key: key)
      : _storage.write(key: key, value: value);
}

/// Keeps values in memory only. Used in tests.
class MemoryKeyValueStore implements KeyValueStore {
  final Map<String, String> values = {};

  @override
  Future<String?> read(String key) async => values[key];

  @override
  Future<void> write(String key, String? value) async {
    if (value == null) {
      values.remove(key);
    } else {
      values[key] = value;
    }
  }
}
