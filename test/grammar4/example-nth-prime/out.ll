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

define i1 @isPrime(i64 %0) {
entry:
  %v.n.17 = alloca i64, align 8
  %v.i.20 = alloca i64, align 8
  store i64 %0, ptr %v.n.17, align 8
  %t.18 = load i64, ptr %v.n.17, align 8
  %t.19 = icmp slt i64 %t.18, 2
  br i1 %t.19, label %if.then.6, label %if.end.7
if.then.6:
  ret i1 false
if.end.7:
  store i64 2, ptr %v.i.20, align 8
  br label %while.cond.8
while.cond.8:
  %t.21 = load i64, ptr %v.i.20, align 8
  %t.22 = load i64, ptr %v.i.20, align 8
  %t.23 = mul i64 %t.21, %t.22
  %t.24 = load i64, ptr %v.n.17, align 8
  %t.25 = icmp sle i64 %t.23, %t.24
  br i1 %t.25, label %while.body.9, label %while.end.10
while.body.9:
  %t.26 = load i64, ptr %v.n.17, align 8
  %t.27 = load i64, ptr %v.i.20, align 8
  %t.28 = srem i64 %t.26, %t.27
  %t.29 = icmp eq i64 %t.28, 0
  br i1 %t.29, label %if.then.11, label %if.end.12
if.then.11:
  ret i1 false
if.end.12:
  %t.30 = load i64, ptr %v.i.20, align 8
  %t.31 = add i64 %t.30, 1
  store i64 %t.31, ptr %v.i.20, align 8
  br label %while.cond.8
while.end.10:
  ret i1 true
}

define i64 @main() {
entry:
  %v.count.32 = alloca i64, align 8
  %v.n.33 = alloca i64, align 8
  store i64 0, ptr %v.count.32, align 8
  store i64 1, ptr %v.n.33, align 8
  br label %while.cond.13
while.cond.13:
  %t.34 = load i64, ptr %v.count.32, align 8
  %t.35 = icmp slt i64 %t.34, 10
  br i1 %t.35, label %while.body.14, label %while.end.15
while.body.14:
  %t.36 = load i64, ptr %v.n.33, align 8
  %t.37 = add i64 %t.36, 1
  store i64 %t.37, ptr %v.n.33, align 8
  %t.38 = load i64, ptr %v.n.33, align 8
  %t.39 = call i1 @isPrime(i64 %t.38)
  br i1 %t.39, label %if.then.16, label %if.end.17
if.then.16:
  %t.40 = load i64, ptr %v.count.32, align 8
  %t.41 = add i64 %t.40, 1
  store i64 %t.41, ptr %v.count.32, align 8
  br label %if.end.17
if.end.17:
  br label %while.cond.13
while.end.15:
  %t.42 = load i64, ptr %v.n.33, align 8
  %t.43 = call i64 @printInt(i64 %t.42)
  %t.44 = call i64 @putchar(i64 10)
  ret i64 0
}

