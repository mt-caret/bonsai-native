open! Core

module Effect = Bonsai.Effect

type edge_insets =
  { top : float
  ; start : float
  ; bottom : float
  ; end_ : float
  }
[@@deriving sexp_of]

type frame =
  { width : float option
  ; height : float option
  }
[@@deriving sexp_of]

type toolbar_item =
  { id : string
  ; title : string
  ; on_click : unit Effect.t
  }

type tab =
  { title : string
  ; on_select : unit Effect.t
  }

type node

val text : string -> node
val button : ?is_enabled:bool -> string -> on_click:unit Effect.t -> node
val text_field
  :  ?placeholder:string
  -> text:string
  -> on_change:(string -> unit Effect.t)
  -> unit
  -> node

val vstack : ?spacing:float -> node list -> node
val hstack : ?spacing:float -> node list -> node
val scroll_view : node -> node
val list : 'a list -> key:('a -> string) -> row:('a -> node) -> node
val navigation_stack : node list -> node
val image : string -> node
val custom_view : ?key:string -> kind:string -> unit -> node
val padding : ?insets:edge_insets -> node -> node
val frame : ?width:float -> ?height:float -> node -> node
val searchable : text:string -> on_change:(string -> unit Effect.t) -> node -> node
val toolbar_item : id:string -> title:string -> on_click:unit Effect.t -> toolbar_item
val toolbar : toolbar_item list -> node -> node
val sheet
  :  is_presented:bool
  -> content:node
  -> ?on_dismiss:unit Effect.t
  -> node
  -> node

val tab : title:string -> on_select:unit Effect.t -> tab

(** A row of tabs (a Material 3 [TabRow] on Android). [selected] is the index of the
    current tab in the list; an index outside the list marks no tab as current. *)
val tab_row : selected:int -> tab list -> node

(** How much of the app's root view the platform's own UI covers along each edge, in the
    units of [padding] (dp on Android). The Android shell draws the root edge to edge and
    reports the status bar, the navigation bar and the display cutout here; it keeps the
    root above the keyboard itself, so the keyboard is not included. Pad what must stay
    visible and tappable by these insets, e.g. [padding ~insets node] at the root.

    Zero until the shell has reported the insets. *)
val window_insets : Bonsai.graph @ local -> edge_insets Bonsai.t

(** What {!window_insets} returns from the next stabilization on, in every app of the
    process (the shell has one window). For the platform glue that reports them. *)
val set_window_insets : edge_insets -> unit

module Bridge : sig
  type t

  val render : schedule_event:(unit Effect.t -> unit) -> node -> t
  val json : t -> string
  val dispatch_click : t -> int -> unit
  val dispatch_change : t -> int -> text:string -> unit
end

module App_driver : sig
  type ('result, 'rendered) t

  val create
    :  ?optimize:bool
    -> time_source:Bonsai.Time_source.t
    -> (Bonsai.graph @ local -> 'result Bonsai.t)
    -> render:(schedule_event:(unit Effect.t -> unit) -> 'result -> 'rendered)
    -> update:
         ('rendered -> schedule_event:(unit Effect.t -> unit) -> 'result -> 'rendered)
    -> ('result, 'rendered) t

  val flush : ('result, 'rendered) t -> unit
  val flush_and_render : ('result, 'rendered) t -> unit
  val schedule_event : ('result, 'rendered) t -> unit Effect.t -> unit
  val schedule_event_and_render : ('result, 'rendered) t -> unit Effect.t -> unit
  val rendered : ('result, 'rendered) t -> 'rendered option
end

module App : sig
  type t

  val create
    :  ?optimize:bool
    -> time_source:Bonsai.Time_source.t
    -> (Bonsai.graph @ local -> node Bonsai.t)
    -> t

  val render_json : t -> string
  val dispatch_click : t -> int -> unit
  val dispatch_change : t -> int -> text:string -> unit
end
