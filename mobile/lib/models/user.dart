class User {
  const User({
    required this.id,
    required this.username,
    this.email,
    this.displayName,
    this.bio,
    this.avatarUrl,
  });

  final int id;
  final String username;

  /// Only present for your own account.
  final String? email;
  final String? displayName;
  final String? bio;
  final String? avatarUrl;

  String get name =>
      (displayName != null && displayName!.isNotEmpty) ? displayName! : username;

  factory User.fromJson(Map<String, dynamic> json) => User(
        id: (json['id'] as num).toInt(),
        username: json['username'] as String,
        email: json['email'] as String?,
        displayName: json['displayName'] as String?,
        bio: json['bio'] as String?,
        avatarUrl: json['avatarUrl'] as String?,
      );
}
