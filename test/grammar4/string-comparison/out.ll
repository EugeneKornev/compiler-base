; ModuleID = 'spl'
source_filename = "spl"
target datalayout = "e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-i128:128-f80:128-n8:16:32:64-S128"
target triple = "x86_64-unknown-linux-gnu"

@.str.0 = private constant [6 x i8] c"hello\00"

declare i32 @strcmp(ptr, ptr)

define i64 @main() {
entry:
  %v.a.1 = alloca ptr, align 8
  %v.b.2 = alloca ptr, align 8
  store ptr @.str.0, ptr %v.a.1, align 8
  store ptr @.str.0, ptr %v.b.2, align 8
  %t.3 = load ptr, ptr %v.a.1, align 8
  %t.4 = load ptr, ptr %v.b.2, align 8
  %t.5 = call i32 @strcmp(ptr %t.3, ptr %t.4)
  %t.6 = icmp eq i32 %t.5, 0
  br i1 %t.6, label %if.then.1, label %if.else.3
if.then.1:
  ret i64 1
if.else.3:
  ret i64 0
if.end.2:
  ret i64 0
}

