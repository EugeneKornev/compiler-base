; ModuleID = 'spl'
source_filename = "spl"
target datalayout = "e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-i128:128-f80:128-n8:16:32:64-S128"
target triple = "x86_64-unknown-linux-gnu"

define i64 @main() {
entry:
  %v.x.1 = alloca i64, align 8
  %v.y.4 = alloca i1, align 1
  store i64 1, ptr %v.x.1, align 8
  %t.2 = load i64, ptr %v.x.1, align 8
  %t.3 = trunc i64 %t.2 to i1
  store i1 %t.3, ptr %v.y.4, align 1
  %t.5 = load i1, ptr %v.y.4, align 1
  br i1 %t.5, label %if.then.1, label %if.else.3
if.then.1:
  ret i64 1
if.else.3:
  ret i64 0
if.end.2:
  ret i64 0
}

