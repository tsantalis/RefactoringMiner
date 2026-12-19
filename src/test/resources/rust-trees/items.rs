#![allow(x)]
#[cfg(all(a, not(b)))]
#[doc = "x"]
pub(crate) enum E<T> where T: Copy { #[a] A = 1, B(pub u8, T), C { x: u8 } }
struct T(u8);
pub unsafe trait Tr<'a>: Sized + 'a { type X: Y; type Z = u8; const C: u8; async fn f(&self) -> ! ; }
impl<'a, const N: usize> !Tr for [u8; N] {}
extern "C" { static mut G: *const u8; }
extern crate foo as bar;
mod m;
type A<T = u8> = (T, [u8], &'static str);
pub const unsafe extern "C" fn g() {}
static S: &str = r#"a"# ;
fn h() { 'l: loop { break 'l 1; continue; } let Some(x) = y else { return; }; m!{}; ; async move {}; unsafe {}; true; 'c'; b'c'; 1.5; a..=b; ..; x as u8; -x; *x; !x; a[0]; x?; x.await; (1,); (); [1; 2]; f(&mut x, &raw const y); }
/// outer doc
#[derive(Debug, Clone)]
pub(crate) struct S<'a, T: Clone> { pub x: &'a mut T, y: Vec<u8> }
// plain
impl<T> S<'_, T> where T: Copy {
    pub fn new(x: i32, mut y: String) -> Self { let a = x.foo::<u8>(1).bar; std::mem::take(&mut y); Self::C; a += 1; s.0; }
}
