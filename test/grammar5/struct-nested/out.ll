; ModuleID = 'spl'
source_filename = "spl"
target datalayout = "e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-i128:128-f80:128-n8:16:32:64-S128"
target triple = "x86_64-unknown-linux-gnu"

%Inner = type { i64 }
%Outer = type { %Inner, i64 }

define i64 @main() {
entry:
  %v.o.1 = alloca %Outer, align 8
  store %Outer zeroinitializer, ptr %v.o.1, align 8
  %t.2 = getelementptr inbounds nuw %Outer, ptr %v.o.1, i32 0, i32 0
  %t.3 = getelementptr inbounds nuw %Inner, ptr %t.2, i32 0, i32 0
  store i64 42, ptr %t.3, align 8
  %t.4 = getelementptr inbounds nuw %Outer, ptr %v.o.1, i32 0, i32 1
  store i64 7, ptr %t.4, align 8
  %t.5 = getelementptr inbounds nuw %Outer, ptr %v.o.1, i32 0, i32 0
  %t.6 = getelementptr inbounds nuw %Inner, ptr %t.5, i32 0, i32 0
  %t.7 = load i64, ptr %t.6, align 8
  %t.8 = getelementptr inbounds nuw %Outer, ptr %v.o.1, i32 0, i32 1
  %t.9 = load i64, ptr %t.8, align 8
  %t.10 = add i64 %t.7, %t.9
  ret i64 %t.10
}

