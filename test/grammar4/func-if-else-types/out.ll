; ModuleID = 'spl'
source_filename = "spl"
target datalayout = "e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-i128:128-f80:128-n8:16:32:64-S128"
target triple = "x86_64-unknown-linux-gnu"

define i64 @max(i64 %0, i64 %1) {
entry:
  %v.a.1 = alloca i64, align 8
  %v.b.2 = alloca i64, align 8
  store i64 %0, ptr %v.a.1, align 8
  store i64 %1, ptr %v.b.2, align 8
  %t.3 = load i64, ptr %v.a.1, align 8
  %t.4 = load i64, ptr %v.b.2, align 8
  %t.5 = icmp sgt i64 %t.3, %t.4
  br i1 %t.5, label %if.then.1, label %if.else.3
if.then.1:
  %t.6 = load i64, ptr %v.a.1, align 8
  ret i64 %t.6
if.else.3:
  %t.7 = load i64, ptr %v.b.2, align 8
  ret i64 %t.7
if.end.2:
  ret i64 0
}

define i64 @main() {
entry:
  %v.m.9 = alloca i64, align 8
  %t.8 = call i64 @max(i64 7, i64 12)
  store i64 %t.8, ptr %v.m.9, align 8
  %t.10 = load i64, ptr %v.m.9, align 8
  ret i64 %t.10
}

