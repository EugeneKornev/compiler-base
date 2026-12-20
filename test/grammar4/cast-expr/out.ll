; ModuleID = 'spl'
source_filename = "spl"
target datalayout = "e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-i128:128-f80:128-n8:16:32:64-S128"
target triple = "x86_64-unknown-linux-gnu"

define i64 @main() {
entry:
  %v.x.1 = alloca i8, align 1
  %v.y.4 = alloca i16, align 2
  %v.z.7 = alloca i32, align 4
  %v.w.10 = alloca i64, align 8
  store i8 42, ptr %v.x.1, align 1
  %t.2 = load i8, ptr %v.x.1, align 1
  %t.3 = sext i8 %t.2 to i16
  store i16 %t.3, ptr %v.y.4, align 2
  %t.5 = load i16, ptr %v.y.4, align 2
  %t.6 = sext i16 %t.5 to i32
  store i32 %t.6, ptr %v.z.7, align 4
  %t.8 = load i32, ptr %v.z.7, align 4
  %t.9 = sext i32 %t.8 to i64
  store i64 %t.9, ptr %v.w.10, align 8
  %t.11 = load i64, ptr %v.w.10, align 8
  ret i64 %t.11
}

