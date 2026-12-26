# Confere nos dados do Unicode do Perl (5.38: Unicode 15.0, o mesmo do Java 21) o que a leitura dos
# emails e a Normalizacao supõem. Uso: perl unicode.pl
use strict; use warnings;
use utf8;
use Unicode::Normalize qw(NFKD getCombinClass);
binmode STDOUT, ':utf8';
# 1. Default_Ignorable_Code_Point, em intervalos.
my @di; my $ini;
for my $c (0 .. 0x10FFFF) {
    my $e = chr($c) =~ /\p{Default_Ignorable_Code_Point}/ ? 1 : 0;
    if ($e && !defined $ini) { $ini = $c }
    if (!$e && defined $ini) { push @di, [$ini, $c - 1]; undef $ini }
}
print "DI: ", join(", ", map { $_->[0] == $_->[1] ? sprintf("%04X", $_->[0]) : sprintf("%04X-%04X", @$_) } @di), "\n";
# 2. ccc != 0 implica gc Mn ou Mc?
my @fora;
for my $c (0 .. 0x10FFFF) {
    next unless getCombinClass($c);
    push @fora, sprintf("U+%04X", $c) unless chr($c) =~ /\p{gc=Mn}|\p{gc=Mc}/;
}
print "ccc != 0 fora de Mn/Mc: ", (@fora ? join(" ", @fora) : "nenhum"), "\n";
# 3. Fora de Mn, Mc, Me, Lm, Sk: a NFKD começa por um não inicial? Ou não tem nenhum inicial?
my (@comeca, @semInicial);
for my $c (0 .. 0x10FFFF) {
    my $ch = chr($c);
    next if $ch =~ /\p{gc=Mn}|\p{gc=Mc}|\p{gc=Me}|\p{gc=Lm}|\p{gc=Sk}|\p{gc=Cn}|\p{gc=Cs}/;
    my @d = map { ord } split //, NFKD($ch);
    push @comeca, sprintf("U+%04X", $c) if getCombinClass($d[0]);
    push @semInicial, sprintf("U+%04X", $c) unless grep { !getCombinClass($_) } @d;
}
print "fora das 5 categorias, NFKD começa por não inicial: ", (@comeca ? join(" ", @comeca) : "nenhum"), "\n";
print "fora das 5 categorias, NFKD sem nenhum inicial: ", (@semInicial ? join(" ", @semInicial) : "nenhum"), "\n";
# 4. Quem, dentro das 5 categorias, começa por não inicial sem ser marca (para saber porque Lm e Sk lá estão).
my @mod;
for my $c (0 .. 0x10FFFF) {
    my $ch = chr($c);
    next unless $ch =~ /\p{gc=Lm}|\p{gc=Sk}/;
    my @d = map { ord } split //, NFKD($ch);
    push @mod, sprintf("U+%04X", $c) if getCombinClass($d[0]);
}
print "Lm ou Sk cuja NFKD começa por não inicial: ", (@mod ? join(" ", @mod) : "nenhum"), "\n";
