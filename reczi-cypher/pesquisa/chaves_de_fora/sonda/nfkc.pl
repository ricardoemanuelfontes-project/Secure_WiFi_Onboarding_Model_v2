# Confere que a NFKC nunca dá um carater invisível nem de controlo a partir de um que se vê.
# Uso: perl nfkc.pl
use strict; use warnings;
use utf8; binmode STDOUT, ':utf8';
use Unicode::Normalize qw(NFKC);
my @casos;
for my $c (0 .. 0x10FFFF) {
    my $ch = chr($c);
    next if $ch =~ /\p{gc=Cn}|\p{gc=Cs}|\p{Default_Ignorable_Code_Point}|\p{gc=Cc}/;
    my $n = NFKC($ch);
    push @casos, sprintf("U+%04X", $c) if $n =~ /\p{Default_Ignorable_Code_Point}|\p{gc=Cc}/;
}
print "NFKC de um carater visível que dá um invisível ou um controlo: ", (@casos ? join(" ", @casos) : "nenhum"), "\n";
