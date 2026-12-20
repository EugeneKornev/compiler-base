; ModuleID = 'spl'
source_filename = "spl"
target datalayout = "e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-i128:128-f80:128-n8:16:32:64-S128"
target triple = "x86_64-unknown-linux-gnu"

%Mixed = type { i8, i16, i32, i64, i1, ptr }

@.str.0 = private constant [3 x i8] c"hi\00"

define i64 @main() {
entry:
  %v.m.1 = alloca %Mixed, align 8
  %v.result.8 = alloca i64, align 8
  store %Mixed zeroinitializer, ptr %v.m.1, align 8
  %t.2 = getelementptr inbounds nuw %Mixed, ptr %v.m.1, i32 0, i32 0
  store i8 1, ptr %t.2, align 1
  %t.3 = getelementptr inbounds nuw %Mixed, ptr %v.m.1, i32 0, i32 1
  store i16 2, ptr %t.3, align 2
  %t.4 = getelementptr inbounds nuw %Mixed, ptr %v.m.1, i32 0, i32 2
  store i32 3, ptr %t.4, align 4
  %t.5 = getelementptr inbounds nuw %Mixed, ptr %v.m.1, i32 0, i32 3
  store i64 4, ptr %t.5, align 8
  %t.6 = getelementptr inbounds nuw %Mixed, ptr %v.m.1, i32 0, i32 4
  store i1 true, ptr %t.6, align 1
  %t.7 = getelementptr inbounds nuw %Mixed, ptr %v.m.1, i32 0, i32 5
  store ptr @.str.0, ptr %t.7, align 8
  store i64 0, ptr %v.result.8, align 8
  %t.9 = getelementptr inbounds nuw %Mixed, ptr %v.m.1, i32 0, i32 0
  %t.10 = load i8, ptr %t.9, align 1
  %t.11 = sext i8 %t.10 to i64
  %t.12 = getelementptr inbounds nuw %Mixed, ptr %v.m.1, i32 0, i32 1
  %t.13 = load i16, ptr %t.12, align 2
  %t.14 = sext i16 %t.13 to i64
  %t.15 = add i64 %t.11, %t.14
  %t.16 = getelementptr inbounds nuw %Mixed, ptr %v.m.1, i32 0, i32 2
  %t.17 = load i32, ptr %t.16, align 4
  %t.18 = sext i32 %t.17 to i64
  %t.19 = add i64 %t.15, %t.18
  %t.20 = getelementptr inbounds nuw %Mixed, ptr %v.m.1, i32 0, i32 3
  %t.21 = load i64, ptr %t.20, align 8
  %t.22 = add i64 %t.19, %t.21
  store i64 %t.22, ptr %v.result.8, align 8
  %t.23 = load i64, ptr %v.result.8, align 8
  ret i64 %t.23
}

