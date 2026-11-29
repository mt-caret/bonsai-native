open! Core
module Native = Bonsai_native

(* A root padded by its window insets, over a two-tab row and the selected index. *)
let create_app () =
  Native.App.create
    ~time_source:(Bonsai.Time_source.create ~start:Time_ns.epoch)
    (fun (local_ graph) ->
       let open Bonsai.Let_syntax in
       let insets = Native.window_insets graph in
       let selected, set_selected = Bonsai.state 0 graph in
       let%arr insets and selected and set_selected in
       Native.vstack
         [ Native.tab_row
             ~selected
             (List.mapi [ "One"; "Two" ] ~f:(fun index title ->
                Native.tab ~title ~on_select:(set_selected index)))
         ; Native.text (Int.to_string selected)
         ]
       |> Native.padding ~insets)
;;

let%expect_test "window_insets: zero until the shell sets them, then what it set" =
  let app = create_app () in
  print_endline (Native.App.render_json app);
  [%expect {| {"type":"vstack","spacing":null,"children":[{"type":"tabRow","selected":0,"tabs":[{"title":"One","eventId":1},{"title":"Two","eventId":2}],"modifiers":[]},{"type":"text","text":"0","modifiers":[]}],"modifiers":[{"type":"padding","top":0.0,"start":0.0,"bottom":0.0,"end":0.0}]} |}];
  Native.set_window_insets { top = 52.; start = 0.; bottom = 24.; end_ = 16. };
  print_endline (Native.App.render_json app);
  [%expect {| {"type":"vstack","spacing":null,"children":[{"type":"tabRow","selected":0,"tabs":[{"title":"One","eventId":1},{"title":"Two","eventId":2}],"modifiers":[]},{"type":"text","text":"0","modifiers":[]}],"modifiers":[{"type":"padding","top":52.0,"start":0.0,"bottom":24.0,"end":16.0}]} |}]
;;

let%expect_test "tab_row: tapping a tab (event 2 = \"Two\") runs its on_select" =
  let app = create_app () in
  ignore (Native.App.render_json app : string);
  Native.App.dispatch_click app 2;
  print_endline (Native.App.render_json app);
  [%expect {| {"type":"vstack","spacing":null,"children":[{"type":"tabRow","selected":1,"tabs":[{"title":"One","eventId":1},{"title":"Two","eventId":2}],"modifiers":[]},{"type":"text","text":"1","modifiers":[]}],"modifiers":[{"type":"padding","top":52.0,"start":0.0,"bottom":24.0,"end":16.0}]} |}]
;;

(* A host that retries a failed creation (the Android bridge does) needs the
   exception out of [App.create]; deferred into a stabilization instead, it would
   leave Incremental unusable for every app. Last in this file for that reason. *)
let%expect_test "a component that raises while its graph is built makes App.create raise" =
  (match
     Native.App.create
       ~time_source:(Bonsai.Time_source.create ~start:Time_ns.epoch)
       (fun (local_ (_ : Bonsai.graph)) -> failwith "boom at creation")
   with
   | (_ : Native.App.t) -> print_endline "created"
   | exception exn -> print_s [%sexp (exn : exn)]);
  [%expect {| (Failure "boom at creation") |}]
;;
