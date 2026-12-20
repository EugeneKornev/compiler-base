; ModuleID = 'spl'
source_filename = "spl"
target datalayout = "e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-i128:128-f80:128-n8:16:32:64-S128"
target triple = "x86_64-unknown-linux-gnu"

define i64 @main() {
entry:
  %v.arr.1 = alloca [10 x i64], align 8
  %v.sum.13 = alloca i64, align 8
  store [10 x i64] zeroinitializer, ptr %v.arr.1, align 8
  %t.2 = getelementptr [10 x i64], ptr %v.arr.1, i32 0, i64 0
  store i64 1, ptr %t.2, align 8
  %t.3 = getelementptr [10 x i64], ptr %v.arr.1, i32 0, i64 1
  store i64 2, ptr %t.3, align 8
  %t.4 = getelementptr [10 x i64], ptr %v.arr.1, i32 0, i64 2
  store i64 3, ptr %t.4, align 8
  %t.5 = getelementptr [10 x i64], ptr %v.arr.1, i32 0, i64 0
  %t.6 = load i64, ptr %t.5, align 8
  %t.7 = getelementptr [10 x i64], ptr %v.arr.1, i32 0, i64 1
  %t.8 = load i64, ptr %t.7, align 8
  %t.9 = add i64 %t.6, %t.8
  %t.10 = getelementptr [10 x i64], ptr %v.arr.1, i32 0, i64 2
  %t.11 = load i64, ptr %t.10, align 8
  %t.12 = add i64 %t.9, %t.11
  store i64 %t.12, ptr %v.sum.13, align 8
  %t.14 = load i64, ptr %v.sum.13, align 8
  ret i64 %t.14
}

