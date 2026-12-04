import 'package:flutter/material.dart';

import '../models/user.dart';

/// Round photo, or the first letter of the name when there is no photo.
class UserAvatar extends StatelessWidget {
  const UserAvatar({super.key, required this.user, this.radius = 24});

  final User user;
  final double radius;

  @override
  Widget build(BuildContext context) {
    final url = user.avatarUrl;
    final letter = user.name.isEmpty ? '?' : user.name[0].toUpperCase();
    return CircleAvatar(
      radius: radius,
      foregroundImage: url != null ? NetworkImage(url) : null,
      child: Text(letter, style: TextStyle(fontSize: radius * 0.8)),
    );
  }
}

/// Photo, name, @username and bio, stacked in the middle.
class ProfileHeader extends StatelessWidget {
  const ProfileHeader({super.key, required this.user});

  final User user;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final bio = user.bio;
    return Column(
      children: [
        UserAvatar(user: user, radius: 48),
        const SizedBox(height: 16),
        Text(user.name, textAlign: TextAlign.center, style: theme.textTheme.headlineSmall),
        const SizedBox(height: 4),
        Text('@${user.username}', textAlign: TextAlign.center),
        if (bio != null && bio.isNotEmpty) ...[
          const SizedBox(height: 12),
          Text(bio, textAlign: TextAlign.center, style: theme.textTheme.bodyLarge),
        ],
      ],
    );
  }
}
