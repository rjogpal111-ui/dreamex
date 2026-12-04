import 'user.dart';

class Comment {
  const Comment({required this.id, required this.body, required this.author});

  final int id;
  final String body;
  final User author;

  factory Comment.fromJson(Map<String, dynamic> json) => Comment(
        id: (json['id'] as num).toInt(),
        body: json['body'] as String,
        author: User.fromJson(json['author'] as Map<String, dynamic>),
      );
}
