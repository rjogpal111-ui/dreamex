/// Short counts for small labels: 999, 1.2K, 15K, 3.4M.
String compactCount(int n) {
  if (n < 1000) return '$n';
  if (n < 1000000) return _short(n / 1000, 'K');
  if (n < 1000000000) return _short(n / 1000000, 'M');
  return _short(n / 1000000000, 'B');
}

String _short(double value, String unit) {
  // One decimal under 10 (1.2K), none above (15K). Never round up into "1000K".
  final text = value < 10 ? ((value * 10).floor() / 10).toStringAsFixed(1) : value.floor().toString();
  return '${text.endsWith('.0') ? text.substring(0, text.length - 2) : text}$unit';
}

/// "1 view", "12 views", "1.2K views".
String viewsLabel(int n) => n == 1 ? '1 view' : '${compactCount(n)} views';
