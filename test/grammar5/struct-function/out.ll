; ModuleID = 'spl'
source_filename = "spl"
target datalayout = "e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-i128:128-f80:128-n8:16:32:64-S128"
target triple = "x86_64-unknown-linux-gnu"

%Point = type { i64, i64 }

declare void @llvm.memcpy.p0.p0.i64(ptr noalias nocapture writeonly, ptr noalias nocapture readonly, i64, i1 immarg)

define %Point @makePoint(i64 %0, i64 %1) {
entry:
  %v.px.1 = alloca i64, align 8
  %v.py.2 = alloca i64, align 8
  %v.p.3 = alloca %Point, align 8
  store i64 %0, ptr %v.px.1, align 8
  store i64 %1, ptr %v.py.2, align 8
  store %Point zeroinitializer, ptr %v.p.3, align 8
  %t.4 = getelementptr inbounds nuw %Point, ptr %v.p.3, i32 0, i32 0
  %t.5 = load i64, ptr %v.px.1, align 8
  store i64 %t.5, ptr %t.4, align 8
  %t.6 = getelementptr inbounds nuw %Point, ptr %v.p.3, i32 0, i32 1
  %t.7 = load i64, ptr %v.py.2, align 8
  store i64 %t.7, ptr %t.6, align 8
  %t.8 = load %Point, ptr %v.p.3, align 8
  ret %Point %t.8
}

define i64 @main() {
entry:
  %v.pt.9 = alloca %Point, align 8
  %v.copy.11 = alloca %Point, align 8
  %v.result.17 = alloca i64, align 8
  store %Point zeroinitializer, ptr %v.pt.9, align 8
  %t.10 = call %Point @makePoint(i64 3, i64 4)
  store %Point %t.10, ptr %v.copy.11, align 8
  call void @llvm.memcpy.p0.p0.i64(ptr align 1 %v.pt.9, ptr align 1 %v.copy.11, i64 ptrtoint (ptr getelementptr (%Point, ptr null, i32 1) to i64), i1 false)
  %t.12 = getelementptr inbounds nuw %Point, ptr %v.pt.9, i32 0, i32 0
  %t.13 = load i64, ptr %t.12, align 8
  %t.14 = getelementptr inbounds nuw %Point, ptr %v.pt.9, i32 0, i32 1
  %t.15 = load i64, ptr %t.14, align 8
  %t.16 = add i64 %t.13, %t.15
  store i64 %t.16, ptr %v.result.17, align 8
  %t.18 = load i64, ptr %v.result.17, align 8
  ret i64 %t.18
}

