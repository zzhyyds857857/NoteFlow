#!/bin/bash
PID=$(netstat -ano | grep ":8086" | grep LISTENING | awk '{print $5}' | head -1)
if [ -n "$PID" ]; then taskkill //PID $PID //F >/dev/null 2>&1; fi
sleep 3
cd /d/StudyProject/xiaohashu/xiaohashu/xiaohashu-note/xiaohashu-note-biz || exit 1
exec /d/jdk-17/bin/java.exe "@D:/StudyProject/xiaohashu/perf/tools/args-note.txt"
