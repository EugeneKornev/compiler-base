; ModuleID = 'spl'
source_filename = "spl"
target datalayout = "e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-i128:128-f80:128-n8:16:32:64-S128"
target triple = "x86_64-unknown-linux-gnu"

%Point = type { i64, i64 }

define i64 @main() {
entry:
  %v.p.1 = alloca %Point, align 8
  %v.arr.2 = alloca [8 x i64], align 8
  store %Point zeroinitializer, ptr %v.p.1, align 8
  store [8 x i64] zeroinitializer, ptr %v.arr.2, align 8
  %t.3 = getelementptr inbounds nuw %Point, ptr %v.p.1, i32 0, i32 0
  store i64 100, ptr %t.3, align 8
  %t.4 = getelementptr inbounds nuw %Point, ptr %v.p.1, i32 0, i32 1
  store i64 150, ptr %t.4, align 8
  %t.5 = getelementptr [8 x i64], ptr %v.arr.2, i32 0, i64 0
  %t.6 = getelementptr inbounds nuw %Point, ptr %v.p.1, i32 0, i32 0
  %t.7 = load i64, ptr %t.6, align 8
  store i64 %t.7, ptr %t.5, align 8
  %t.8 = getelementptr [8 x i64], ptr %v.arr.2, i32 0, i64 1
  %t.9 = getelementptr inbounds nuw %Point, ptr %v.p.1, i32 0, i32 1
  %t.10 = load i64, ptr %t.9, align 8
  store i64 %t.10, ptr %t.8, align 8
  %t.11 = getelementptr [8 x i64], ptr %v.arr.2, i32 0, i64 0
  %t.12 = load i64, ptr %t.11, align 8
  %t.13 = getelementptr [8 x i64], ptr %v.arr.2, i32 0, i64 1
  %t.14 = load i64, ptr %t.13, align 8
  %t.15 = add i64 %t.12, %t.14
  ret i64 %t.15
}

