; ModuleID = 'spl'
source_filename = "spl"
target datalayout = "e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-i128:128-f80:128-n8:16:32:64-S128"
target triple = "x86_64-unknown-linux-gnu"

%Rectangle = type { i64, i64 }

define i64 @main() {
entry:
  %v.r.1 = alloca %Rectangle, align 8
  %v.area.9 = alloca i64, align 8
  store %Rectangle zeroinitializer, ptr %v.r.1, align 8
  %t.2 = getelementptr inbounds nuw %Rectangle, ptr %v.r.1, i32 0, i32 0
  store i64 15, ptr %t.2, align 8
  %t.3 = getelementptr inbounds nuw %Rectangle, ptr %v.r.1, i32 0, i32 1
  store i64 10, ptr %t.3, align 8
  %t.4 = getelementptr inbounds nuw %Rectangle, ptr %v.r.1, i32 0, i32 0
  %t.5 = load i64, ptr %t.4, align 8
  %t.6 = getelementptr inbounds nuw %Rectangle, ptr %v.r.1, i32 0, i32 1
  %t.7 = load i64, ptr %t.6, align 8
  %t.8 = mul i64 %t.5, %t.7
  store i64 %t.8, ptr %v.area.9, align 8
  %t.10 = load i64, ptr %v.area.9, align 8
  ret i64 %t.10
}

