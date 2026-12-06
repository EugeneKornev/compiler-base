; ModuleID = 'spl'
source_filename = "spl"
target datalayout = "e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-i128:128-f80:128-n8:16:32:64-S128"
target triple = "x86_64-unknown-linux-gnu"

define i64 @main() {
entry:
  %v.i32.1 = alloca i32, align 4
  %v.i16.4 = alloca i16, align 2
  %v.i64.7 = alloca i64, align 8
  store i32 250, ptr %v.i32.1, align 4
  %t.2 = load i32, ptr %v.i32.1, align 4
  %t.3 = trunc i32 %t.2 to i16
  store i16 %t.3, ptr %v.i16.4, align 2
  %t.5 = load i16, ptr %v.i16.4, align 2
  %t.6 = sext i16 %t.5 to i64
  store i64 %t.6, ptr %v.i64.7, align 8
  %t.8 = load i64, ptr %v.i64.7, align 8
  ret i64 %t.8
}

