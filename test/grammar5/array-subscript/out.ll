; ModuleID = 'spl'
source_filename = "spl"
target datalayout = "e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-i128:128-f80:128-n8:16:32:64-S128"
target triple = "x86_64-unknown-linux-gnu"

define i64 @main() {
entry:
  %v.arr.1 = alloca [5 x i64], align 8
  %v.i.2 = alloca i64, align 8
  %v.result.10 = alloca i64, align 8
  store [5 x i64] zeroinitializer, ptr %v.arr.1, align 8
  store i64 0, ptr %v.i.2, align 8
  store i64 0, ptr %v.i.2, align 8
  %t.3 = getelementptr [5 x i64], ptr %v.arr.1, i32 0, i64 0
  store i64 10, ptr %t.3, align 8
  %t.4 = getelementptr [5 x i64], ptr %v.arr.1, i32 0, i64 1
  store i64 20, ptr %t.4, align 8
  %t.5 = getelementptr [5 x i64], ptr %v.arr.1, i32 0, i64 2
  store i64 30, ptr %t.5, align 8
  %t.6 = getelementptr [5 x i64], ptr %v.arr.1, i32 0, i64 3
  store i64 40, ptr %t.6, align 8
  %t.7 = getelementptr [5 x i64], ptr %v.arr.1, i32 0, i64 4
  store i64 50, ptr %t.7, align 8
  %t.8 = getelementptr [5 x i64], ptr %v.arr.1, i32 0, i64 2
  %t.9 = load i64, ptr %t.8, align 8
  store i64 %t.9, ptr %v.result.10, align 8
  %t.11 = load i64, ptr %v.result.10, align 8
  ret i64 %t.11
}

