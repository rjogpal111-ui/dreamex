import 'dart:async';

import 'package:flutter/material.dart';

import '../api/api_client.dart';
import '../auth/auth_controller.dart';
import '../models/inbox.dart';
import '../models/user.dart';
import '../widgets/profile_header.dart';

/// One-to-one chat. Checks for new messages every few seconds while open.
class ChatScreen extends StatefulWidget {
  const ChatScreen({super.key, required this.controller, required this.other});

  final AuthController controller;
  final User other;

  @override
  State<ChatScreen> createState() => _ChatScreenState();
}

class _ChatScreenState extends State<ChatScreen> {
  final _text = TextEditingController();
  List<ChatMessage>? _messages;
  String? _error;
  bool _sending = false;
  Timer? _poll;

  @override
  void initState() {
    super.initState();
    _load();
    _poll = Timer.periodic(const Duration(seconds: 5), (_) => _load());
  }

  @override
  void dispose() {
    _poll?.cancel();
    _text.dispose();
    widget.controller.refreshUnread();
    super.dispose();
  }

  Future<void> _load() async {
    final token = widget.controller.token;
    if (token == null) return;
    try {
      final messages = await widget.controller.api.chat(token, widget.other.username);
      if (mounted) {
        setState(() {
          _messages = messages;
          _error = null;
        });
      }
    } on ApiException catch (e) {
      if (mounted && _messages == null) setState(() => _error = e.message);
    }
  }

  Future<void> _send() async {
    final token = widget.controller.token;
    final text = _text.text.trim();
    if (token == null || text.isEmpty || _sending) return;
    setState(() => _sending = true);
    try {
      final sent = await widget.controller.api.sendMessage(token, widget.other.username, text);
      _text.clear();
      if (mounted) setState(() => _messages = [sent, ...?_messages]);
    } on ApiException catch (e) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(e.message)));
    } finally {
      if (mounted) setState(() => _sending = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final messages = _messages;
    Widget body;
    if (_error != null) {
      body = Center(child: Text(_error!));
    } else if (messages == null) {
      body = const Center(child: CircularProgressIndicator());
    } else if (messages.isEmpty) {
      body = Center(child: Text('Say hi to @${widget.other.username} 👋'));
    } else {
      body = ListView.builder(
        reverse: true,
        padding: const EdgeInsets.all(12),
        itemCount: messages.length,
        itemBuilder: (context, index) {
          final m = messages[index];
          return Align(
            alignment: m.fromMe ? Alignment.centerRight : Alignment.centerLeft,
            child: Container(
              margin: const EdgeInsets.symmetric(vertical: 3),
              padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 9),
              constraints: BoxConstraints(maxWidth: MediaQuery.of(context).size.width * 0.75),
              decoration: BoxDecoration(
                color: m.fromMe ? theme.colorScheme.primary : theme.colorScheme.surfaceContainerHighest,
                borderRadius: BorderRadius.circular(18),
              ),
              child: Text(m.body,
                  style: TextStyle(
                      color: m.fromMe ? theme.colorScheme.onPrimary : theme.colorScheme.onSurface)),
            ),
          );
        },
      );
    }
    return Scaffold(
      appBar: AppBar(
        title: Row(children: [
          UserAvatar(user: widget.other, radius: 16),
          const SizedBox(width: 10),
          Flexible(child: Text(widget.other.name, overflow: TextOverflow.ellipsis)),
        ]),
      ),
      body: SafeArea(
        child: Column(children: [
          Expanded(child: body),
          const Divider(height: 1),
          Padding(
            padding: const EdgeInsets.fromLTRB(12, 8, 4, 8),
            child: Row(children: [
              Expanded(
                child: TextField(
                  controller: _text,
                  minLines: 1,
                  maxLines: 4,
                  maxLength: 1000,
                  textInputAction: TextInputAction.send,
                  onSubmitted: (_) => _send(),
                  decoration: const InputDecoration(
                    hintText: 'Message...',
                    counterText: '',
                    border: OutlineInputBorder(),
                    isDense: true,
                  ),
                ),
              ),
              IconButton(
                tooltip: 'Send',
                onPressed: _sending ? null : _send,
                icon: const Icon(Icons.send),
              ),
            ]),
          ),
        ]),
      ),
    );
  }
}
