; ModuleID = 'spl'
source_filename = "spl"
target datalayout = "e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-i128:128-f80:128-n8:16:32:64-S128"
target triple = "x86_64-unknown-linux-gnu"

declare void @println_int(i64)

define i64 @fact(i64 %0) {
entry:
  %v.n.1 = alloca i64, align 8
  store i64 %0, ptr %v.n.1, align 8
  %t.2 = load i64, ptr %v.n.1, align 8
  %t.3 = icmp sle i64 %t.2, 1
  br i1 %t.3, label %if.then.1, label %if.end.2
if.then.1:
  ret i64 1
if.end.2:
  %t.4 = load i64, ptr %v.n.1, align 8
  %t.5 = load i64, ptr %v.n.1, align 8
  %t.6 = sub i64 %t.5, 1
  %t.7 = call i64 @fact(i64 %t.6)
  %t.8 = mul i64 %t.4, %t.7
  ret i64 %t.8
}

define i64 @main() {
entry:
  %t.9 = call i64 @fact(i64 5)
  call void @println_int(i64 %t.9)
  ret i64 0
}

