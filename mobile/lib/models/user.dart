class User {
  const User({
    required this.id,
    required this.email,
    required this.username,
    this.displayName,
  });

  final int id;
  final String email;
  final String username;
  final String? displayName;

  String get name =>
      (displayName != null && displayName!.isNotEmpty) ? displayName! : username;

  factory User.fromJson(Map<String, dynamic> json) => User(
        id: (json['id'] as num).toInt(),
        email: json['email'] as String,
        username: json['username'] as String,
        displayName: json['displayName'] as String?,
      );
}
