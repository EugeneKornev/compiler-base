; ModuleID = 'spl'
source_filename = "spl"
target datalayout = "e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-i128:128-f80:128-n8:16:32:64-S128"
target triple = "x86_64-unknown-linux-gnu"

%Point = type { i64, i64 }

define i64 @main() {
entry:
  %v.pts.1 = alloca [2 x %Point], align 8
  store [2 x %Point] zeroinitializer, ptr %v.pts.1, align 8
  %t.2 = getelementptr [2 x %Point], ptr %v.pts.1, i32 0, i64 0
  %t.3 = getelementptr inbounds nuw %Point, ptr %t.2, i32 0, i32 0
  store i64 1, ptr %t.3, align 8
  %t.4 = getelementptr [2 x %Point], ptr %v.pts.1, i32 0, i64 0
  %t.5 = getelementptr inbounds nuw %Point, ptr %t.4, i32 0, i32 1
  store i64 2, ptr %t.5, align 8
  %t.6 = getelementptr [2 x %Point], ptr %v.pts.1, i32 0, i64 1
  %t.7 = getelementptr inbounds nuw %Point, ptr %t.6, i32 0, i32 0
  store i64 3, ptr %t.7, align 8
  %t.8 = getelementptr [2 x %Point], ptr %v.pts.1, i32 0, i64 1
  %t.9 = getelementptr inbounds nuw %Point, ptr %t.8, i32 0, i32 1
  store i64 4, ptr %t.9, align 8
  %t.10 = getelementptr [2 x %Point], ptr %v.pts.1, i32 0, i64 0
  %t.11 = getelementptr inbounds nuw %Point, ptr %t.10, i32 0, i32 0
  %t.12 = load i64, ptr %t.11, align 8
  %t.13 = getelementptr [2 x %Point], ptr %v.pts.1, i32 0, i64 1
  %t.14 = getelementptr inbounds nuw %Point, ptr %t.13, i32 0, i32 1
  %t.15 = load i64, ptr %t.14, align 8
  %t.16 = add i64 %t.12, %t.15
  ret i64 %t.16
}

