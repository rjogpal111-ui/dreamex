import 'package:dreamex/util/format.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  test('counts are shortened for small labels', () {
    expect(compactCount(0), '0');
    expect(compactCount(999), '999');
    expect(compactCount(1000), '1K');
    expect(compactCount(1250), '1.2K');
    expect(compactCount(9999), '9.9K');
    expect(compactCount(15400), '15K');
    expect(compactCount(999999), '999K');
    expect(compactCount(3400000), '3.4M');
  });

  test('view labels', () {
    expect(viewsLabel(1), '1 view');
    expect(viewsLabel(0), '0 views');
    expect(viewsLabel(2500), '2.5K views');
  });
}
