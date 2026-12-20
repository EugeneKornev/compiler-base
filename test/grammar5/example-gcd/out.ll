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

define i64 @gcd(i64 %0, i64 %1) {
entry:
  %v.a.17 = alloca i64, align 8
  %v.b.18 = alloca i64, align 8
  %v.t.24 = alloca i64, align 8
  store i64 %0, ptr %v.a.17, align 8
  store i64 %1, ptr %v.b.18, align 8
  br label %while.cond.6
while.cond.6:
  %t.19 = load i64, ptr %v.b.18, align 8
  %t.20 = icmp sgt i64 %t.19, 0
  br i1 %t.20, label %while.body.7, label %while.end.8
while.body.7:
  %t.21 = load i64, ptr %v.a.17, align 8
  %t.22 = load i64, ptr %v.b.18, align 8
  %t.23 = srem i64 %t.21, %t.22
  store i64 %t.23, ptr %v.t.24, align 8
  %t.25 = load i64, ptr %v.b.18, align 8
  store i64 %t.25, ptr %v.a.17, align 8
  %t.26 = load i64, ptr %v.t.24, align 8
  store i64 %t.26, ptr %v.b.18, align 8
  br label %while.cond.6
while.end.8:
  %t.27 = load i64, ptr %v.a.17, align 8
  ret i64 %t.27
}

define i64 @main() {
entry:
  %t.28 = call i64 @gcd(i64 462, i64 1071)
  %t.29 = call i64 @printInt(i64 %t.28)
  %t.30 = call i64 @putchar(i64 10)
  ret i64 0
}

