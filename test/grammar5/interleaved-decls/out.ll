; ModuleID = 'spl'
source_filename = "spl"
target datalayout = "e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-i128:128-f80:128-n8:16:32:64-S128"
target triple = "x86_64-unknown-linux-gnu"

%Point = type { i64, i64 }

declare void @println_int(i64)

define i64 @bar() {
entry:
  ret i64 42
}

declare void @putchar(i8)

define i64 @baz(%Point %0) {
entry:
  %v.p.1 = alloca %Point, align 8
  store %Point %0, ptr %v.p.1, align 8
  %t.2 = getelementptr inbounds nuw %Point, ptr %v.p.1, i32 0, i32 0
  %t.3 = load i64, ptr %t.2, align 8
  %t.4 = getelementptr inbounds nuw %Point, ptr %v.p.1, i32 0, i32 1
  %t.5 = load i64, ptr %t.4, align 8
  %t.6 = add i64 %t.3, %t.5
  ret i64 %t.6
}

define %Point @makePoint(i64 %0, i64 %1) {
entry:
  %v.px.7 = alloca i64, align 8
  %v.py.8 = alloca i64, align 8
  %v.p.9 = alloca %Point, align 8
  store i64 %0, ptr %v.px.7, align 8
  store i64 %1, ptr %v.py.8, align 8
  store %Point zeroinitializer, ptr %v.p.9, align 8
  %t.10 = getelementptr inbounds nuw %Point, ptr %v.p.9, i32 0, i32 0
  %t.11 = load i64, ptr %v.px.7, align 8
  store i64 %t.11, ptr %t.10, align 8
  %t.12 = getelementptr inbounds nuw %Point, ptr %v.p.9, i32 0, i32 1
  %t.13 = load i64, ptr %v.py.8, align 8
  store i64 %t.13, ptr %t.12, align 8
  %t.14 = load %Point, ptr %v.p.9, align 8
  ret %Point %t.14
}

define i64 @main() {
entry:
  call void @putchar(i8 66)
  call void @putchar(i8 10)
  %t.15 = call %Point @makePoint(i64 4, i64 5)
  %t.16 = call i64 @baz(%Point %t.15)
  call void @println_int(i64 %t.16)
  %t.17 = call i64 @bar()
  ret i64 %t.17
}

