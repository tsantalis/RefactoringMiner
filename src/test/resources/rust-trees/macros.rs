macro_rules! m {
    ($x:expr, $($y:tt),* $(,)?) => { let a = &*$x; $( f($y); )* };
    (impl<$($gen:ident)*> $t:ty) => { impl<$($gen),*> Tr for $t where Self: 'static {} };
    [$($sup:ident)::+] => ()
}
#[cfg(all(feature = "x", not(test)))]
#[cfg_attr(docsrs, doc(cfg(feature = "y")))]
#[derive(Debug)]
struct S;
fn g() { assert_eq!(a, b, "{} {}", 'c', 1.5); vec![1; 2]; println!("{x:?}", x = &raw const y); m!(u8 'a 'static mut self); }
