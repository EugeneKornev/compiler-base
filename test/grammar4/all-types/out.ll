; ModuleID = 'spl'
source_filename = "spl"
target datalayout = "e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-i128:128-f80:128-n8:16:32:64-S128"
target triple = "x86_64-unknown-linux-gnu"

@.str.0 = private constant [3 x i8] c"hi\00"

define i64 @main() {
entry:
  %v.a.1 = alloca i8, align 1
  %v.b.2 = alloca i16, align 2
  %v.c.3 = alloca i32, align 4
  %v.d.4 = alloca i64, align 8
  %v.e.5 = alloca i1, align 1
  %v.f.6 = alloca ptr, align 8
  store i8 1, ptr %v.a.1, align 1
  store i16 2, ptr %v.b.2, align 2
  store i32 3, ptr %v.c.3, align 4
  store i64 4, ptr %v.d.4, align 8
  store i1 true, ptr %v.e.5, align 1
  store ptr @.str.0, ptr %v.f.6, align 8
  %t.7 = load i64, ptr %v.d.4, align 8
  ret i64 %t.7
}

