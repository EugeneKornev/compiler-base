; ModuleID = 'spl'
source_filename = "spl"
target datalayout = "e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-i128:128-f80:128-n8:16:32:64-S128"
target triple = "x86_64-unknown-linux-gnu"

declare i64 @putchar(i64)

define i64 @printInt(i64 %0) {
entry:
  %v.n.1 = alloca i64, align 8
  store i64 %0, ptr %v.n.1, align 8
  %t.2 = load i64, ptr %v.n.1, align 8
  %t.3 = icmp slt i64 %t.2, 0
  br i1 %t.3, label %if.then.1, label %if.else.3
if.then.1:
  %t.4 = call i64 @putchar(i64 45)
  %t.5 = load i64, ptr %v.n.1, align 8
  %t.6 = sub i64 0, %t.5
  %t.7 = call i64 @printInt(i64 %t.6)
  br label %if.end.2
if.else.3:
  %t.8 = load i64, ptr %v.n.1, align 8
  %t.9 = icmp sge i64 %t.8, 10
  br i1 %t.9, label %if.then.4, label %if.end.5
if.then.4:
  %t.10 = load i64, ptr %v.n.1, align 8
  %t.11 = sdiv i64 %t.10, 10
  %t.12 = call i64 @printInt(i64 %t.11)
  br label %if.end.5
if.end.5:
  %t.13 = load i64, ptr %v.n.1, align 8
  %t.14 = srem i64 %t.13, 10
  %t.15 = add i64 48, %t.14
  %t.16 = call i64 @putchar(i64 %t.15)
  br label %if.end.2
if.end.2:
  ret i64 0
}

define i64 @printBin(i64 %0) {
entry:
  %v.n.17 = alloca i64, align 8
  store i64 %0, ptr %v.n.17, align 8
  %t.18 = load i64, ptr %v.n.17, align 8
  %t.19 = icmp sge i64 %t.18, 2
  br i1 %t.19, label %if.then.6, label %if.end.7
if.then.6:
  %t.20 = load i64, ptr %v.n.17, align 8
  %t.21 = sdiv i64 %t.20, 2
  %t.22 = call i64 @printBin(i64 %t.21)
  br label %if.end.7
if.end.7:
  %t.23 = load i64, ptr %v.n.17, align 8
  %t.24 = srem i64 %t.23, 2
  %t.25 = add i64 48, %t.24
  %t.26 = call i64 @putchar(i64 %t.25)
  ret i64 0
}

define i64 @main() {
entry:
  %t.27 = call i64 @printBin(i64 156)
  %t.28 = call i64 @putchar(i64 10)
  ret i64 0
}

