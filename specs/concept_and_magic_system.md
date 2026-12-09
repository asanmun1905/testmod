# Frieren Magic Mod - Sistema de Magia y Especificación de Diseño

## 1. Filosofía del Sistema (El Principio de Visualización)
En el universo de Frieren, la magia no es simplemente "gastar maná para lanzar una bola de fuego".
La regla de oro es: **"En el mundo de la magia, lo que no puedes visualizar, no se puede hacer realidad."**

### 1.1 El Núcleo de Maná del Jugador
* **Maná Máximo (Max Mana)**: Crece con el uso continuo, el estudio de grimorios y la meditación.
* **Tasa de Regeneración (Regen Rate)**: Pasiva, pero se incrementa drásticamente al estar quieto o meditando.
* **Detección de Maná (Mana Sense)**:
  * Permite ver a través de bloques el flujo de maná de entidades vivas, monstruos o magos rivales preparando un hechizo.
  * Muestra el tiempo de carga del oponente.
* **Supresión de Maná (Mana Concealment)**:
  * Activable/desactivable por el jugador.
  * Oculta el nivel de maná aparente ante otros magos y reduce el radio de detección de los monstruos hostiles (los monstruos creen que eres un ser indefenso o no te detectan).
  * Desventaja: Mientras suprimes tu maná, tu regeneración efectiva es mucho más lenta y no puedes castear hechizos de alto calibre sin antes liberar el flujo.

### 1.2 Mecánica de Canalización e Inestabilidad
* **Carga Dinámica (Charge Time)**:
  * **Toque rápido (Instant/Quick cast)**: Hechizo rápido, menor potencia, menor gasto.
  * **Canalización sostenida (Sustained cast)**: Mayor concentración. El jugador visualiza un impacto más amplio o mayor penetración.
* **Inestabilidad por Movimiento/Daño**:
  * Si el jugador recibe daño severo o se mueve bruscamente sin suficiente maestría, la visualización se quiebra ("Spell Interrupted"), perdiendo una fracción del maná sin liberar el hechizo.

---

## 2. Catálogo Inicial de Hechizos

### 2.1 Magia Ofensiva Básica: **Zoltraak** (La Magia Mata-Demonios)
* **Descripción**: Disparo de energía concentrado de penetración pura.
* **Comportamiento**:
  * Proyectil de alta velocidad con efecto perforante.
  * Ignora protecciones mundanas estándar (armaduras de hierro/diamante tienen efectividad reducida frente a la penetración de Zoltraak).
  * Es neutralizado o mitigado por el escudo de Magia Defensiva.
* **Variantes**:
  * *Zoltraak Rápido*: Ráfagas cortas para combate ágil.
  * *Zoltraak Concentrado (Sniper)*: Largo alcance, estela masiva de partículas, atraviesa múltiples enemigos.

### 2.2 Magia de Catástrofe: **Judradjim** (Rayo Devastador)
* **Descripción**: El hechizo utilizado por Serie y Frieren capaz de alterar la atmósfera y desatar truenos cataclísmicos.
* **Comportamiento**:
  * Requiere canalización prolongada.
  * Desciende una columna masiva de relámpagos arcanos y ondas de choque sónicas en el punto designado.
  * Destruye defensas mágicas ligeras e inflige daño explosivo de área.

### 2.3 Magia Elemental Antigua: **Vollzanbel** (Hell Fire / Fuego Infernal)
* **Descripción**: Llamas infernales de calor absoluto.
* **Comportamiento**:
  * Ignora la inmunidad ordinaria al fuego (puede quemar criaturas del Nether).
  * Deja llamas arcanas en el suelo que no se apagan fácilmente con agua.

### 2.4 Magia Defensiva: **Escudo Hexagonal**
* **Descripción**: Barrera geométrica mágica concentrada frente al hechicero.
* **Comportamiento**:
  * Bloquea proyectiles y ataques mágicos directos (como Zoltraak).
  * Cada impacto drena maná del lanzador. Si el impacto supera el maná restante, el escudo se fragmenta con efecto visual de cristales rotos y el mago sufre retroceso.

### 2.5 Magia Cotidiana y de Folklor (Frieren Style)
* **Hechizo de Campo de Flores**: Transmuta el terreno circundante en un prado de flores exóticas (útil para decoración, apicultura y lore).
* **Hechizo de Limpieza de Óxido**: Limpia instantáneamente bloques de cobre oxidados y devuelve el brillo a metales.
* **Hechizo de Encendido Rápido**: Enciende fogatas, antorchas y hornos sin carbón ni mechero.

---

## 3. Grimorios y Sistema de Estudio

* **Origen**:
  * No se craftean con recetas normales de papel. Se encuentran en ruinas arcanas, templos del desierto, fortalezas y cofres de mazmorras.
* **Estudio y Descifrado**:
  * El jugador debe estudiar el grimorio a lo largo del tiempo o mediante un atril de estudio arcano.
  * Cada sesión de descifrado descifra runas y desvela el concepto mental del hechizo.
  * Una vez comprendido al 100%, el hechizo pasa al repertorio mental del jugador.

---

## 4. Báculos, Canalizadores y Transmutación

* **Función**: Un hechicero sin báculo puede lanzar hechizos básicos con las manos desnudas, pero sufre mayor inestabilidad y rango limitado. El báculo estabiliza la visualización y amplifica el alcance.
* **Tipos y Crafteo**:
  * Báculos iniciales de madera y gemas de cuarzo/amatista.
  * Báculos antiguos o legendarios encontrados exclusivamente en estructuras raras.
  * **Hechizo de Creación / Transmutación**: Hechiceros avanzados pueden canalizar materiales directamente en el mundo para ensamblar su propio báculo personalizado.
* **Aldeanos y Mobs Mágicos**:
  * Profesión de aldeano: *Magus / Forjador de Báculos*, que repara varitas y vende gemas canalizadoras.
