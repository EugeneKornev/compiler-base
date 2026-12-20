; ModuleID = 'spl'
source_filename = "spl"
target datalayout = "e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-i128:128-f80:128-n8:16:32:64-S128"
target triple = "x86_64-unknown-linux-gnu"

define i64 @main() {
entry:
  %v.x.1 = alloca i1, align 1
  %v.y.4 = alloca i64, align 8
  store i1 true, ptr %v.x.1, align 1
  %t.2 = load i1, ptr %v.x.1, align 1
  %t.3 = zext i1 %t.2 to i64
  store i64 %t.3, ptr %v.y.4, align 8
  %t.5 = load i64, ptr %v.y.4, align 8
  ret i64 %t.5
}

