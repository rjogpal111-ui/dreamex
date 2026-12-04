import 'package:flutter/material.dart';
import 'package:image_picker/image_picker.dart';

import '../api/api_client.dart';
import '../auth/auth_controller.dart';
import 'cloudinary_uploader.dart';

/// Pick a photo from the gallery, upload it and make it the profile photo.
Future<void> changeProfilePhoto(BuildContext context, AuthController controller) async {
  final messenger = ScaffoldMessenger.of(context);
  final token = controller.token;
  if (token == null) return;

  final picked = await ImagePicker().pickImage(
    source: ImageSource.gallery,
    maxWidth: 1024,
    maxHeight: 1024,
    imageQuality: 85,
  );
  if (picked == null) return;

  messenger.showSnackBar(const SnackBar(content: Text('Uploading photo...')));
  try {
    final ticket = await controller.api.uploadTicket(token, 'avatar');
    final uploaded = await CloudinaryUploader().upload(picked.path, ticket);
    final user = await controller.api.setAvatar(token, uploaded.publicId);
    controller.updateUser(user);
    messenger
      ..hideCurrentSnackBar()
      ..showSnackBar(const SnackBar(content: Text('Profile photo updated')));
  } on ApiException catch (e) {
    messenger
      ..hideCurrentSnackBar()
      ..showSnackBar(SnackBar(content: Text(e.message)));
  }
}
