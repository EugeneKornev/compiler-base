; ModuleID = 'spl'
source_filename = "spl"
target datalayout = "e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-i128:128-f80:128-n8:16:32:64-S128"
target triple = "x86_64-unknown-linux-gnu"

%Pair = type { i64, i64 }

define i64 @main() {
entry:
  %v.p.1 = alloca %Pair, align 8
  %v.arr.2 = alloca [4 x i64], align 8
  store %Pair zeroinitializer, ptr %v.p.1, align 8
  store [4 x i64] zeroinitializer, ptr %v.arr.2, align 8
  %t.3 = getelementptr inbounds nuw %Pair, ptr %v.p.1, i32 0, i32 0
  store i64 10, ptr %t.3, align 8
  %t.4 = getelementptr inbounds nuw %Pair, ptr %v.p.1, i32 0, i32 1
  store i64 20, ptr %t.4, align 8
  %t.5 = getelementptr [4 x i64], ptr %v.arr.2, i32 0, i64 0
  %t.6 = getelementptr inbounds nuw %Pair, ptr %v.p.1, i32 0, i32 0
  %t.7 = load i64, ptr %t.6, align 8
  store i64 %t.7, ptr %t.5, align 8
  %t.8 = getelementptr [4 x i64], ptr %v.arr.2, i32 0, i64 1
  %t.9 = getelementptr inbounds nuw %Pair, ptr %v.p.1, i32 0, i32 1
  %t.10 = load i64, ptr %t.9, align 8
  store i64 %t.10, ptr %t.8, align 8
  %t.11 = getelementptr inbounds nuw %Pair, ptr %v.p.1, i32 0, i32 0
  %t.12 = getelementptr [4 x i64], ptr %v.arr.2, i32 0, i64 0
  %t.13 = load i64, ptr %t.12, align 8
  %t.14 = getelementptr [4 x i64], ptr %v.arr.2, i32 0, i64 1
  %t.15 = load i64, ptr %t.14, align 8
  %t.16 = add i64 %t.13, %t.15
  store i64 %t.16, ptr %t.11, align 8
  %t.17 = getelementptr inbounds nuw %Pair, ptr %v.p.1, i32 0, i32 0
  %t.18 = load i64, ptr %t.17, align 8
  ret i64 %t.18
}

