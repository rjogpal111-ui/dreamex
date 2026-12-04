import 'package:flutter/material.dart';

import '../api/api_client.dart';
import '../auth/auth_controller.dart';

const _reasons = [
  'Spam or scam',
  'Nudity or sexual content',
  'Violence or dangerous acts',
  'Hate or harassment',
  'Pretending to be someone else',
  'Something else',
];

/// Asks why, then sends a report about a video or a person.
Future<void> showReportDialog(
  BuildContext context, {
  required AuthController controller,
  int? videoId,
  String? username,
}) async {
  final messenger = ScaffoldMessenger.of(context);
  final reason = await showDialog<String>(
    context: context,
    builder: (dialogContext) => SimpleDialog(
      title: Text(videoId != null ? 'Report video' : 'Report @$username'),
      children: [
        for (final r in _reasons)
          SimpleDialogOption(
            onPressed: () => Navigator.of(dialogContext).pop(r),
            child: Padding(padding: const EdgeInsets.symmetric(vertical: 6), child: Text(r)),
          ),
      ],
    ),
  );
  final token = controller.token;
  if (reason == null || token == null) return;
  try {
    await controller.api.report(token, videoId: videoId, username: username, reason: reason);
    messenger.showSnackBar(const SnackBar(content: Text('Thanks. We will review this.')));
  } on ApiException catch (e) {
    messenger.showSnackBar(SnackBar(content: Text(e.message)));
  }
}
