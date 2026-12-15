import 'dart:async';

import 'package:flutter/foundation.dart';
import 'package:flutter/material.dart';
import 'package:provider/provider.dart';
import 'package:sqflite/sqflite.dart';
import 'package:sqflite_common_ffi_web/sqflite_ffi_web.dart';

import 'data/logistics_repository.dart';
import 'state/app_controller.dart';
import 'ui/home_screen.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  if (kIsWeb) databaseFactory = databaseFactoryFfiWeb;
  runApp(
    ChangeNotifierProvider(
      create: (_) {
        final controller = AppController(LogisticsRepository());
        unawaited(controller.initialize());
        return controller;
      },
      child: const MakeLogistcsApp(),
    ),
  );
}

class MakeLogistcsApp extends StatelessWidget {
  const MakeLogistcsApp({super.key});

  @override
  Widget build(BuildContext context) => MaterialApp(
        title: 'MakeLogistcs',
        debugShowCheckedModeBanner: false,
        theme: ThemeData(
          colorScheme: ColorScheme.fromSeed(
            seedColor: const Color(0xFF174A78),
            brightness: Brightness.light,
          ),
          useMaterial3: true,
          inputDecorationTheme: const InputDecorationTheme(
            border: OutlineInputBorder(),
          ),
        ),
        home: const HomeScreen(),
      );
}
