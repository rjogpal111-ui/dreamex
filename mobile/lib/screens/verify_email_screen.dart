import 'package:flutter/material.dart';

import '../api/api_client.dart';
import '../auth/auth_controller.dart';

/// Shown after sign-up until the 6-digit code from the welcome email is typed in.
class VerifyEmailScreen extends StatefulWidget {
  const VerifyEmailScreen({super.key, required this.controller});

  final AuthController controller;

  @override
  State<VerifyEmailScreen> createState() => _VerifyEmailScreenState();
}

class _VerifyEmailScreenState extends State<VerifyEmailScreen> {
  final _code = TextEditingController();
  bool _busy = false;
  String? _error;
  String? _info;

  @override
  void dispose() {
    _code.dispose();
    super.dispose();
  }

  Future<void> _verify() async {
    final code = _code.text.trim();
    if (code.length != 6) {
      setState(() => _error = 'Enter the 6-digit code from the email');
      return;
    }
    setState(() {
      _busy = true;
      _error = null;
      _info = null;
    });
    try {
      // On success the app switches to the home screen by itself.
      await widget.controller.verifyEmail(code);
    } on ApiException catch (e) {
      if (mounted) setState(() => _error = e.fieldErrors['code'] ?? e.message);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  Future<void> _resend() async {
    setState(() {
      _busy = true;
      _error = null;
      _info = null;
    });
    try {
      await widget.controller.resendVerification();
      if (mounted) setState(() => _info = 'New code sent. Check your inbox and spam folder.');
    } on ApiException catch (e) {
      if (mounted) setState(() => _error = e.message);
    } finally {
      if (mounted) setState(() => _busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final email = widget.controller.user?.email ?? 'your email';
    return Scaffold(
      appBar: AppBar(
        title: const Text('Confirm your email'),
        actions: [
          TextButton(
            onPressed: _busy ? null : widget.controller.logout,
            child: const Text('Log out'),
          ),
        ],
      ),
      body: SafeArea(
        child: ListView(padding: const EdgeInsets.all(24), children: [
          Icon(Icons.mark_email_unread_outlined, size: 64, color: theme.colorScheme.primary),
          const SizedBox(height: 16),
          Text(
            'We sent a 6-digit code to $email. Type it below to start posting, commenting and messaging.',
            style: theme.textTheme.bodyLarge,
            textAlign: TextAlign.center,
          ),
          const SizedBox(height: 24),
          TextField(
            controller: _code,
            keyboardType: TextInputType.number,
            maxLength: 6,
            textAlign: TextAlign.center,
            style: theme.textTheme.headlineSmall?.copyWith(letterSpacing: 8),
            decoration: const InputDecoration(labelText: '6-digit code', border: OutlineInputBorder()),
            onSubmitted: (_) => _verify(),
          ),
          if (_error != null) ...[
            const SizedBox(height: 4),
            Text(_error!, style: TextStyle(color: theme.colorScheme.error)),
          ],
          if (_info != null) ...[
            const SizedBox(height: 4),
            Text(_info!),
          ],
          const SizedBox(height: 16),
          FilledButton(
            onPressed: _busy ? null : _verify,
            child: _busy
                ? const SizedBox(height: 20, width: 20, child: CircularProgressIndicator(strokeWidth: 2))
                : const Text('Confirm'),
          ),
          TextButton(
            onPressed: _busy ? null : _resend,
            child: const Text('Send a new code'),
          ),
        ]),
      ),
    );
  }
}
