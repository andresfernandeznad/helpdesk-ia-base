#!/usr/bin/env bash
# Creates a small repository with 60 commits, in compensations/practice/history.
# One of them broke the program. Check.java tells whether the version in front of you is right.
set -e
cd "$(dirname "$0")"
if [ -e history ]; then echo "Ya existe practice/history. Bórrala para empezar otra vez."; exit 1; fi
mkdir history
cd history
git init -q
git config user.name "Equipo"
git config user.email "equipo@example.com"

cat > Plans.java <<'JAVA'
class Plans {
  // name, megabits, cents
  static final String[][] ALL = {
      {"Pueblo", "100", "2000"},
      {"Casa", "300", "3000"},
      {"Oficina", "600", "4500"},
  };

  static int cents(String name, int months) {
    for (String[] plan : ALL) {
      if (plan[0].equals(name)) return Integer.parseInt(plan[2]) * months;
    }
    throw new IllegalArgumentException(name);
  }
}
JAVA
cat > Check.java <<'JAVA'
class Check {
  public static void main(String[] args) {
    int year = Plans.cents("Casa", 12);
    System.out.println("Un año de Casa: " + year + " céntimos");
    if (year != 36000) System.exit(1);
  }
}
JAVA
git add -A
git commit -qm "feat: prices of the plans"

broken=$((RANDOM % 40 + 12))
messages=("refactor: tidy the plans" "docs: explain the plans" "style: shorter lines" "refactor: compare names in one place")
for n in $(seq 1 59); do
  if [ "$n" -eq "$broken" ]; then
    sed 's/plan\[0\]\.equals(name)/plan[0].compareTo(name) >= 0/' Plans.java > next && mv next Plans.java
  fi
  echo "// Nota $n" >> Plans.java
  git commit -qam "${messages[$((RANDOM % 4))]}"
done
echo "Hecho: practice/history tiene $(git rev-list --count HEAD) commits. El primero iba bien y el último, no."
