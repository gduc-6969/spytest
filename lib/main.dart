import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

void main() {
  runApp(const MyApp());
}

class MyApp extends StatelessWidget {
  const MyApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'SMS Call Spy',
      theme: ThemeData(primarySwatch: Colors.blue, useMaterial3: true),
      home: const SmsCallScreen(),
    );
  }
}

class SmsCallScreen extends StatefulWidget {
  const SmsCallScreen({super.key});

  @override
  State<SmsCallScreen> createState() => _SmsCallScreenState();
}

class _SmsCallScreenState extends State<SmsCallScreen> {
  static const platform = MethodChannel('spy/smscall');
  List<Map<String, dynamic>> smsData = [];
  List<Map<String, dynamic>> callData = [];
  List<Map<String, dynamic>> contactsData = [];
  List<String> blockedNumbers = [];
  bool permissionsGranted = false;
  String blockingStatus = "";

  @override
  void initState() {
    super.initState();
    _checkPermissions();
    _setupMethodChannel();
  }

  void _setupMethodChannel() {
    platform.setMethodCallHandler((call) async {
      switch (call.method) {
        case 'onSmsReceived':
          setState(() {
            smsData.add(Map<String, dynamic>.from(call.arguments));
          });
          break;
        case 'onCallReceived':
          setState(() {
            callData.add(Map<String, dynamic>.from(call.arguments));
          });
          break;
      }
    });
  }

  Future<void> _checkPermissions() async {
    try {
      bool granted = await platform.invokeMethod('checkPermissions');
      setState(() {
        permissionsGranted = granted;
      });

      if (permissionsGranted) {
        _startMonitoring();
      }
    } on PlatformException catch (e) {
      print("Failed to check permissions: '${e.message}'.");
    }
  }

  Future<void> _requestPermissions() async {
    try {
      bool granted = await platform.invokeMethod('requestPermissions');
      setState(() {
        permissionsGranted = granted;
      });

      if (permissionsGranted) {
        _startMonitoring();
      }
    } on PlatformException catch (e) {
      print("Failed to request permissions: '${e.message}'.");
    }
  }

  Future<void> _startMonitoring() async {
    try {
      await platform.invokeMethod('startMonitoring');
    } on PlatformException catch (e) {
      print("Failed to start monitoring: '${e.message}'.");
    }
  }

  Future<void> _stopMonitoring() async {
    try {
      await platform.invokeMethod('stopMonitoring');
    } on PlatformException catch (e) {
      print("Failed to stop monitoring: '${e.message}'.");
    }
  }

  Future<void> _getSmsHistory() async {
    try {
      final List<dynamic> result = await platform.invokeMethod('getSmsHistory');
      setState(() {
        smsData = result.map((e) => Map<String, dynamic>.from(e)).toList();
      });
    } on PlatformException catch (e) {
      print("Failed to get SMS history: '${e.message}'.");
    }
  }

  Future<void> _getCallHistory() async {
    try {
      final List<dynamic> result = await platform.invokeMethod(
        'getCallHistory',
      );
      setState(() {
        callData = result.map((e) => Map<String, dynamic>.from(e)).toList();
      });
    } on PlatformException catch (e) {
      print("Failed to get call history: '${e.message}'.");
    }
  }

  Future<void> _getContacts() async {
    try {
      final List<dynamic> result = await platform.invokeMethod('getContacts');
      setState(() {
        contactsData = result.map((e) => Map<String, dynamic>.from(e)).toList();
      });
    } on PlatformException catch (e) {
      print("Failed to get contacts: '${e.message}'.");
    }
  }

  Future<void> _getBlockedNumbers() async {
    try {
      final List<dynamic> result = await platform.invokeMethod(
        'getBlockedNumbers',
      );
      setState(() {
        blockedNumbers = result.cast<String>();
      });
    } on PlatformException catch (e) {
      print("Failed to get blocked numbers: '${e.message}'.");
    }
  }

  Future<void> _checkBlockingCapabilities() async {
    try {
      final Map result = await platform.invokeMethod('canBlockNumbers');
      final bool hasCallScreening = await _checkCallScreeningRole();

      String status = result['message'] ?? 'Unknown status';
      if (hasCallScreening) {
        status =
            'Real call blocking is active! Calls will be blocked at system level.';
      }

      setState(() {
        blockingStatus = status;
      });

      if (!result['systemBlocking'] && !hasCallScreening) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(
            content: Text(blockingStatus),
            duration: const Duration(seconds: 5),
            backgroundColor: Colors.orange,
          ),
        );
      }
    } on PlatformException catch (e) {
      print("Failed to check blocking capabilities: '${e.message}'.");
    }
  }

  Future<void> _syncBlockedNumber(String number) async {
    try {
      final bool result = await platform.invokeMethod('syncBlockedNumber', {
        'number': number,
      });
      if (result) {
        setState(() {
          if (!blockedNumbers.contains(number)) {
            blockedNumbers.add(number);
          }
        });
        ScaffoldMessenger.of(
          context,
        ).showSnackBar(SnackBar(content: Text('Number $number synced to app')));
      }
    } on PlatformException catch (e) {
      print("Failed to sync blocked number: '${e.message}'.");
    }
  }

  Future<void> _requestCallScreeningRole() async {
    try {
      final bool result = await platform.invokeMethod(
        'requestCallScreeningRole',
      );
      if (result) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(
            content: Text(
              'Call screening permission granted! Real call blocking is now active.',
            ),
            backgroundColor: Colors.green,
          ),
        );
      } else {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(
            content: Text(
              'Call screening permission denied. Only app-level blocking available.',
            ),
            backgroundColor: Colors.orange,
          ),
        );
      }
    } on PlatformException catch (e) {
      print("Failed to request call screening role: '${e.message}'.");
    }
  }

  Future<void> _requestDialerRole() async {
    try {
      final bool result = await platform.invokeMethod('requestDialerRole');
      if (result) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(
            content: Text(
              'Default dialer permission granted! System-level call blocking is now active.',
            ),
            backgroundColor: Colors.green,
          ),
        );
      } else {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(
            content: Text(
              'Default dialer permission denied. Using alternative blocking methods.',
            ),
            backgroundColor: Colors.orange,
          ),
        );
      }
    } on PlatformException catch (e) {
      print("Failed to request dialer role: '${e.message}'.");
    }
  }

  Future<bool> _checkCallScreeningRole() async {
    try {
      return await platform.invokeMethod('isCallScreeningRoleHeld');
    } on PlatformException catch (e) {
      print("Failed to check call screening role: '${e.message}'.");
      return false;
    }
  }

  Future<void> _testCallBlocking() async {
    try {
      final Map<dynamic, dynamic> result = await platform.invokeMethod(
        'testCallBlocking',
      );

      String statusMessage = '';
      statusMessage += 'Android API: ${result['androidVersion']}\n';
      statusMessage +=
          'Supports Call Screening: ${result['supportsCallScreening']}\n';
      statusMessage +=
          'Call Screening Role Available: ${result['callScreeningRoleAvailable'] ?? 'Unknown'}\n';
      statusMessage +=
          'Call Screening Role Held: ${result['callScreeningRoleHeld']}\n';
      statusMessage +=
          'Local Blocked Numbers: ${result['localBlockedCount']}\n';

      if (result['blockedNumbers'] != null) {
        List<String> numbers = List<String>.from(result['blockedNumbers']);
        statusMessage += 'Blocked: ${numbers.join(', ')}\n';
      }

      if (result['callScreeningRoleHeld'] == true) {
        statusMessage += '\n✅ REAL CALL BLOCKING IS ACTIVE!';
      } else {
        statusMessage +=
            '\n⚠️ Only app-level blocking active. Tap "Call Screening" to enable real blocking.';
      }

      showDialog(
        context: context,
        builder: (context) => AlertDialog(
          title: const Text('Call Blocking Status'),
          content: Text(statusMessage),
          actions: [
            TextButton(
              onPressed: () => Navigator.of(context).pop(),
              child: const Text('OK'),
            ),
          ],
        ),
      );
    } on PlatformException catch (e) {
      print("Failed to test call blocking: '${e.message}'.");
    }
  }

  Future<void> _blockNumber(String number) async {
    try {
      final bool result = await platform.invokeMethod('blockNumber', {
        'number': number,
      });
      if (result) {
        setState(() {
          if (!blockedNumbers.contains(number)) {
            blockedNumbers.add(number);
          }
        });
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text('Number $number blocked successfully')),
        );
      } else {
        ScaffoldMessenger.of(
          context,
        ).showSnackBar(const SnackBar(content: Text('Failed to block number')));
      }
    } on PlatformException catch (e) {
      print("Failed to block number: '${e.message}'.");
      ScaffoldMessenger.of(
        context,
      ).showSnackBar(SnackBar(content: Text('Error: ${e.message}')));
    }
  }

  Future<void> _unblockNumber(String number) async {
    try {
      final bool result = await platform.invokeMethod('unblockNumber', {
        'number': number,
      });
      if (result) {
        setState(() {
          blockedNumbers.remove(number);
        });
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text('Number $number unblocked successfully')),
        );
      } else {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(content: Text('Failed to unblock number')),
        );
      }
    } on PlatformException catch (e) {
      print("Failed to unblock number: '${e.message}'.");
      ScaffoldMessenger.of(
        context,
      ).showSnackBar(SnackBar(content: Text('Error: ${e.message}')));
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: const Text('SMS & Call Monitor'),
        backgroundColor: Theme.of(context).colorScheme.inversePrimary,
      ),
      body: permissionsGranted
          ? _buildMainContent()
          : _buildPermissionRequest(),
    );
  }

  Widget _buildPermissionRequest() {
    return Center(
      child: Column(
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          const Icon(Icons.security, size: 80, color: Colors.red),
          const SizedBox(height: 20),
          const Text(
            'Permissions Required',
            style: TextStyle(fontSize: 24, fontWeight: FontWeight.bold),
          ),
          const SizedBox(height: 10),
          const Text(
            'This app needs SMS and Phone permissions to function.',
            textAlign: TextAlign.center,
          ),
          const SizedBox(height: 20),
          ElevatedButton(
            onPressed: _requestPermissions,
            child: const Text('Grant Permissions'),
          ),
        ],
      ),
    );
  }

  Widget _buildMainContent() {
    return DefaultTabController(
      length: 4,
      child: Column(
        children: [
          const TabBar(
            isScrollable: true,
            tabs: [
              Tab(icon: Icon(Icons.sms), text: 'SMS'),
              Tab(icon: Icon(Icons.call), text: 'Calls'),
              Tab(icon: Icon(Icons.contacts), text: 'Contacts'),
              Tab(icon: Icon(Icons.block), text: 'Blocked'),
            ],
          ),
          Expanded(
            child: TabBarView(
              children: [
                _buildSmsTab(),
                _buildCallTab(),
                _buildContactsTab(),
                _buildBlockedTab(),
              ],
            ),
          ),
        ],
      ),
    );
  }

  Widget _buildSmsTab() {
    return Column(
      children: [
        Padding(
          padding: const EdgeInsets.all(8.0),
          child: Row(
            mainAxisAlignment: MainAxisAlignment.spaceEvenly,
            children: [
              ElevatedButton(
                onPressed: _getSmsHistory,
                child: const Text('Load SMS History'),
              ),
              ElevatedButton(
                onPressed: () => setState(() => smsData.clear()),
                child: const Text('Clear'),
              ),
            ],
          ),
        ),
        Expanded(
          child: ListView.builder(
            itemCount: smsData.length,
            itemBuilder: (context, index) {
              final sms = smsData[index];
              return Card(
                margin: const EdgeInsets.all(8.0),
                child: ListTile(
                  leading: const Icon(Icons.sms),
                  title: Text('From: ${sms['sender'] ?? 'Unknown'}'),
                  subtitle: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text('Message: ${sms['body'] ?? ''}'),
                      Text('Time: ${sms['date'] ?? ''}'),
                    ],
                  ),
                ),
              );
            },
          ),
        ),
      ],
    );
  }

  Widget _buildCallTab() {
    return Column(
      children: [
        Padding(
          padding: const EdgeInsets.all(8.0),
          child: Row(
            mainAxisAlignment: MainAxisAlignment.spaceEvenly,
            children: [
              ElevatedButton(
                onPressed: _getCallHistory,
                child: const Text('Load Call History'),
              ),
              ElevatedButton(
                onPressed: () => setState(() => callData.clear()),
                child: const Text('Clear'),
              ),
            ],
          ),
        ),
        Expanded(
          child: ListView.builder(
            itemCount: callData.length,
            itemBuilder: (context, index) {
              final call = callData[index];
              return Card(
                margin: const EdgeInsets.all(8.0),
                child: ListTile(
                  leading: Icon(
                    call['type'] == 'INCOMING'
                        ? Icons.call_received
                        : Icons.call_made,
                    color: call['type'] == 'INCOMING'
                        ? Colors.green
                        : Colors.blue,
                  ),
                  title: Text(
                    '${call['type']}: ${call['number'] ?? 'Unknown'}',
                  ),
                  subtitle: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text('Duration: ${call['duration'] ?? '0'} seconds'),
                      Text('Time: ${call['date'] ?? ''}'),
                    ],
                  ),
                ),
              );
            },
          ),
        ),
      ],
    );
  }

  Widget _buildContactsTab() {
    return Column(
      children: [
        Padding(
          padding: const EdgeInsets.all(8.0),
          child: Row(
            mainAxisAlignment: MainAxisAlignment.spaceEvenly,
            children: [
              ElevatedButton(
                onPressed: _getContacts,
                child: const Text('Load Contacts'),
              ),
              ElevatedButton(
                onPressed: () => setState(() => contactsData.clear()),
                child: const Text('Clear'),
              ),
            ],
          ),
        ),
        Expanded(
          child: ListView.builder(
            itemCount: contactsData.length,
            itemBuilder: (context, index) {
              final contact = contactsData[index];
              final isBlocked = blockedNumbers.contains(contact['number']);
              return Card(
                margin: const EdgeInsets.all(8.0),
                child: ListTile(
                  leading: const Icon(Icons.person),
                  title: Text(contact['name'] ?? 'Unknown'),
                  subtitle: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text('${contact['type']}: ${contact['number'] ?? ''}'),
                      if (isBlocked)
                        const Text(
                          'BLOCKED',
                          style: TextStyle(
                            color: Colors.red,
                            fontWeight: FontWeight.bold,
                          ),
                        ),
                    ],
                  ),
                  trailing: IconButton(
                    icon: Icon(
                      isBlocked ? Icons.check_circle : Icons.block,
                      color: isBlocked ? Colors.green : Colors.red,
                    ),
                    onPressed: () {
                      if (isBlocked) {
                        _unblockNumber(contact['number']);
                      } else {
                        _blockNumber(contact['number']);
                      }
                    },
                  ),
                ),
              );
            },
          ),
        ),
      ],
    );
  }

  Widget _buildBlockedTab() {
    return SingleChildScrollView(
      child: Column(
        children: [
          if (blockingStatus.isNotEmpty)
            Container(
              width: double.infinity,
              padding: const EdgeInsets.all(8.0),
              margin: const EdgeInsets.all(8.0),
              decoration: BoxDecoration(
                color: Colors.orange.shade100,
                border: Border.all(color: Colors.orange),
                borderRadius: BorderRadius.circular(8.0),
              ),
              child: Text(
                blockingStatus,
                style: const TextStyle(color: Colors.black87, fontSize: 12),
                textAlign: TextAlign.center,
              ),
            ),
          // Compact Setup Section
          Container(
            width: double.infinity,
            padding: const EdgeInsets.all(6.0),
            margin: const EdgeInsets.symmetric(horizontal: 8.0, vertical: 4.0),
            decoration: BoxDecoration(
              color: Colors.blue.shade50,
              border: Border.all(color: Colors.blue),
              borderRadius: BorderRadius.circular(6.0),
            ),
            child: Column(
              children: [
                const Text(
                  'Real Call Blocking',
                  style: TextStyle(
                    fontWeight: FontWeight.bold,
                    color: Colors.blue,
                    fontSize: 14,
                  ),
                ),
                const SizedBox(height: 4),
                Row(
                  mainAxisAlignment: MainAxisAlignment.spaceEvenly,
                  children: [
                    Expanded(
                      child: ElevatedButton(
                        onPressed: _requestCallScreeningRole,
                        style: ElevatedButton.styleFrom(
                          backgroundColor: Colors.blue,
                          foregroundColor: Colors.white,
                          padding: const EdgeInsets.symmetric(
                            horizontal: 8,
                            vertical: 4,
                          ),
                          minimumSize: const Size(0, 32),
                        ),
                        child: const Text(
                          'Call Screening',
                          style: TextStyle(fontSize: 11),
                        ),
                      ),
                    ),
                    const SizedBox(width: 8),
                    Expanded(
                      child: ElevatedButton(
                        onPressed: _requestDialerRole,
                        style: ElevatedButton.styleFrom(
                          backgroundColor: Colors.indigo,
                          foregroundColor: Colors.white,
                          padding: const EdgeInsets.symmetric(
                            horizontal: 8,
                            vertical: 4,
                          ),
                          minimumSize: const Size(0, 32),
                        ),
                        child: const Text(
                          'Default Dialer',
                          style: TextStyle(fontSize: 11),
                        ),
                      ),
                    ),
                  ],
                ),
              ],
            ),
          ),
          // Compact Test & Controls Section
          Container(
            width: double.infinity,
            padding: const EdgeInsets.all(6.0),
            margin: const EdgeInsets.symmetric(horizontal: 8.0, vertical: 4.0),
            decoration: BoxDecoration(
              color: Colors.green.shade50,
              border: Border.all(color: Colors.green),
              borderRadius: BorderRadius.circular(6.0),
            ),
            child: Column(
              children: [
                const Text(
                  'Controls',
                  style: TextStyle(
                    fontWeight: FontWeight.bold,
                    color: Colors.green,
                    fontSize: 14,
                  ),
                ),
                const SizedBox(height: 4),
                Wrap(
                  spacing: 8.0,
                  runSpacing: 4.0,
                  alignment: WrapAlignment.center,
                  children: [
                    ElevatedButton(
                      onPressed: _testCallBlocking,
                      style: ElevatedButton.styleFrom(
                        backgroundColor: Colors.purple,
                        foregroundColor: Colors.white,
                        padding: const EdgeInsets.symmetric(
                          horizontal: 8,
                          vertical: 4,
                        ),
                        minimumSize: const Size(0, 28),
                      ),
                      child: const Text(
                        'Test Blocking',
                        style: TextStyle(fontSize: 10),
                      ),
                    ),
                    ElevatedButton(
                      onPressed: () async {
                        final hasRole = await _checkCallScreeningRole();
                        ScaffoldMessenger.of(context).showSnackBar(
                          SnackBar(
                            content: Text(
                              hasRole
                                  ? 'Real blocking ACTIVE!'
                                  : 'Only app-level blocking',
                            ),
                            backgroundColor: hasRole
                                ? Colors.green
                                : Colors.orange,
                          ),
                        );
                      },
                      style: ElevatedButton.styleFrom(
                        backgroundColor: Colors.green,
                        foregroundColor: Colors.white,
                        padding: const EdgeInsets.symmetric(
                          horizontal: 8,
                          vertical: 4,
                        ),
                        minimumSize: const Size(0, 32),
                      ),
                      child: const Text(
                        'Status',
                        style: TextStyle(fontSize: 12),
                      ),
                    ),
                    ElevatedButton(
                      onPressed: () {
                        _getBlockedNumbers();
                        _checkBlockingCapabilities();
                      },
                      style: ElevatedButton.styleFrom(
                        backgroundColor: Colors.blue,
                        foregroundColor: Colors.white,
                        padding: const EdgeInsets.symmetric(
                          horizontal: 8,
                          vertical: 4,
                        ),
                        minimumSize: const Size(0, 32),
                      ),
                      child: const Text(
                        'Refresh',
                        style: TextStyle(fontSize: 12),
                      ),
                    ),
                    ElevatedButton(
                      onPressed: _showAddBlockDialog,
                      style: ElevatedButton.styleFrom(
                        backgroundColor: Colors.red,
                        foregroundColor: Colors.white,
                        padding: const EdgeInsets.symmetric(
                          horizontal: 8,
                          vertical: 4,
                        ),
                        minimumSize: const Size(0, 32),
                      ),
                      child: const Text(
                        'Add Block',
                        style: TextStyle(fontSize: 12),
                      ),
                    ),
                    ElevatedButton(
                      onPressed: _showSyncDialog,
                      style: ElevatedButton.styleFrom(
                        backgroundColor: Colors.purple,
                        foregroundColor: Colors.white,
                        padding: const EdgeInsets.symmetric(
                          horizontal: 8,
                          vertical: 4,
                        ),
                        minimumSize: const Size(0, 32),
                      ),
                      child: const Text('Sync', style: TextStyle(fontSize: 12)),
                    ),
                  ],
                ),
              ],
            ),
          ),
          // Blocked Numbers List
          Container(
            height: 300, // Fixed height to prevent overflow
            margin: const EdgeInsets.all(8.0),
            child: blockedNumbers.isEmpty
                ? const Center(
                    child: Text(
                      'No blocked numbers.\nUse "Add Block" to add numbers.',
                      textAlign: TextAlign.center,
                      style: TextStyle(color: Colors.grey),
                    ),
                  )
                : ListView.builder(
                    itemCount: blockedNumbers.length,
                    itemBuilder: (context, index) {
                      final number = blockedNumbers[index];
                      return Card(
                        margin: const EdgeInsets.symmetric(
                          horizontal: 4.0,
                          vertical: 2.0,
                        ),
                        child: ListTile(
                          dense: true,
                          leading: const Icon(
                            Icons.block,
                            color: Colors.red,
                            size: 20,
                          ),
                          title: Text(
                            number,
                            style: const TextStyle(fontSize: 14),
                          ),
                          subtitle: const Text(
                            'Blocked Number',
                            style: TextStyle(fontSize: 12),
                          ),
                          trailing: IconButton(
                            icon: const Icon(
                              Icons.delete,
                              color: Colors.red,
                              size: 20,
                            ),
                            onPressed: () => _unblockNumber(number),
                          ),
                        ),
                      );
                    },
                  ),
          ),
        ],
      ),
    );
  }

  void _showAddBlockDialog() {
    final TextEditingController controller = TextEditingController();
    showDialog(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Block Number'),
        content: TextField(
          controller: controller,
          decoration: const InputDecoration(
            labelText: 'Phone Number',
            hintText: 'Enter phone number to block',
          ),
          keyboardType: TextInputType.phone,
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context),
            child: const Text('Cancel'),
          ),
          TextButton(
            onPressed: () {
              final number = controller.text.trim();
              if (number.isNotEmpty) {
                _blockNumber(number);
                Navigator.pop(context);
              }
            },
            child: const Text('Block'),
          ),
        ],
      ),
    );
  }

  void _showSyncDialog() {
    final TextEditingController controller = TextEditingController();
    showDialog(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Sync Blocked Number'),
        content: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            const Text(
              'Enter a number that was blocked in the default phone app to sync it to this app.',
              style: TextStyle(fontSize: 14),
            ),
            const SizedBox(height: 10),
            TextField(
              controller: controller,
              decoration: const InputDecoration(
                labelText: 'Phone Number',
                hintText: 'Enter phone number to sync',
              ),
              keyboardType: TextInputType.phone,
            ),
          ],
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context),
            child: const Text('Cancel'),
          ),
          TextButton(
            onPressed: () {
              final number = controller.text.trim();
              if (number.isNotEmpty) {
                _syncBlockedNumber(number);
                Navigator.pop(context);
              }
            },
            child: const Text('Sync'),
          ),
        ],
      ),
    );
  }

  @override
  void dispose() {
    _stopMonitoring();
    super.dispose();
  }
}
