import 'package:flutter/material.dart';

import '../auth/auth_controller.dart';

/// Lets the user change which server the app talks to.
Future<void> showServerDialog(BuildContext context, AuthController controller) {
  final textController = TextEditingController(text: controller.serverUrl);
  return showDialog<void>(
    context: context,
    builder: (dialogContext) => AlertDialog(
      title: const Text('Server address'),
      content: TextField(
        controller: textController,
        keyboardType: TextInputType.url,
        autocorrect: false,
        decoration: const InputDecoration(hintText: 'http://192.168.1.10:8080'),
      ),
      actions: [
        TextButton(
          onPressed: () => Navigator.of(dialogContext).pop(),
          child: const Text('Cancel'),
        ),
        FilledButton(
          onPressed: () async {
            await controller.setServerUrl(textController.text);
            if (dialogContext.mounted) Navigator.of(dialogContext).pop();
          },
          child: const Text('Save'),
        ),
      ],
    ),
  );
}
