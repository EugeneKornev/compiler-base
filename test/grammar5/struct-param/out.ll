; ModuleID = 'spl'
source_filename = "spl"
target datalayout = "e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-i128:128-f80:128-n8:16:32:64-S128"
target triple = "x86_64-unknown-linux-gnu"

%Point = type { i64, i64 }

define i64 @dotProduct(%Point %0, %Point %1) {
entry:
  %v.a.1 = alloca %Point, align 8
  %v.b.2 = alloca %Point, align 8
  store %Point %0, ptr %v.a.1, align 8
  store %Point %1, ptr %v.b.2, align 8
  %t.3 = getelementptr inbounds nuw %Point, ptr %v.a.1, i32 0, i32 0
  %t.4 = load i64, ptr %t.3, align 8
  %t.5 = getelementptr inbounds nuw %Point, ptr %v.b.2, i32 0, i32 0
  %t.6 = load i64, ptr %t.5, align 8
  %t.7 = mul i64 %t.4, %t.6
  %t.8 = getelementptr inbounds nuw %Point, ptr %v.a.1, i32 0, i32 1
  %t.9 = load i64, ptr %t.8, align 8
  %t.10 = getelementptr inbounds nuw %Point, ptr %v.b.2, i32 0, i32 1
  %t.11 = load i64, ptr %t.10, align 8
  %t.12 = mul i64 %t.9, %t.11
  %t.13 = add i64 %t.7, %t.12
  ret i64 %t.13
}

define i64 @main() {
entry:
  %v.p1.14 = alloca %Point, align 8
  %v.p2.15 = alloca %Point, align 8
  %v.result.23 = alloca i64, align 8
  store %Point zeroinitializer, ptr %v.p1.14, align 8
  store %Point zeroinitializer, ptr %v.p2.15, align 8
  %t.16 = getelementptr inbounds nuw %Point, ptr %v.p1.14, i32 0, i32 0
  store i64 1, ptr %t.16, align 8
  %t.17 = getelementptr inbounds nuw %Point, ptr %v.p1.14, i32 0, i32 1
  store i64 2, ptr %t.17, align 8
  %t.18 = getelementptr inbounds nuw %Point, ptr %v.p2.15, i32 0, i32 0
  store i64 3, ptr %t.18, align 8
  %t.19 = getelementptr inbounds nuw %Point, ptr %v.p2.15, i32 0, i32 1
  store i64 4, ptr %t.19, align 8
  %t.20 = load %Point, ptr %v.p1.14, align 8
  %t.21 = load %Point, ptr %v.p2.15, align 8
  %t.22 = call i64 @dotProduct(%Point %t.20, %Point %t.21)
  store i64 %t.22, ptr %v.result.23, align 8
  %t.24 = load i64, ptr %v.result.23, align 8
  ret i64 %t.24
}

