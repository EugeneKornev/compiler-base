; ModuleID = 'spl'
source_filename = "spl"
target datalayout = "e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-i128:128-f80:128-n8:16:32:64-S128"
target triple = "x86_64-unknown-linux-gnu"

@.str.0 = private constant [5 x i8] c"done\00"
@.str.1 = private constant [3 x i8] c"hi\00"

define void @log(ptr %0) {
entry:
  %v.msg.1 = alloca ptr, align 8
  store ptr %0, ptr %v.msg.1, align 8
  %t.2 = load ptr, ptr %v.msg.1, align 8
  call void @println_string(ptr %t.2)
  ret void
}

define void @maybe(i1 %0) {
entry:
  %v.skip.3 = alloca i1, align 1
  store i1 %0, ptr %v.skip.3, align 1
  %t.4 = load i1, ptr %v.skip.3, align 1
  br i1 %t.4, label %if.then.1, label %if.end.2
if.then.1:
  ret void
if.end.2:
  call void @println_string(ptr @.str.0)
  ret void
}

declare void @println_string(ptr)

define i64 @main() {
entry:
  call void @log(ptr @.str.1)
  call void @maybe(i1 true)
  ret i64 0
}

