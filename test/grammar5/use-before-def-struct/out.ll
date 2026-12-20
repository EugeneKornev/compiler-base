; ModuleID = 'spl'
source_filename = "spl"
target datalayout = "e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-i128:128-f80:128-n8:16:32:64-S128"
target triple = "x86_64-unknown-linux-gnu"

%Config = type { i64, ptr }

@.str.0 = private constant [4 x i8] c"abc\00"

define i64 @main() {
entry:
  %v.c.1 = alloca %Config, align 8
  store %Config zeroinitializer, ptr %v.c.1, align 8
  %t.2 = getelementptr inbounds nuw %Config, ptr %v.c.1, i32 0, i32 0
  store i64 3, ptr %t.2, align 8
  %t.3 = getelementptr inbounds nuw %Config, ptr %v.c.1, i32 0, i32 1
  store ptr @.str.0, ptr %t.3, align 8
  %t.4 = getelementptr inbounds nuw %Config, ptr %v.c.1, i32 0, i32 0
  %t.5 = load i64, ptr %t.4, align 8
  %t.6 = add i64 %t.5, 4
  ret i64 %t.6
}

