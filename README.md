# IscoT_PCD

Projeto de **Programação Concorrente e Distribuída (PCD)** — 2026/27.

O projeto modela um sistema de gestão doméstica através de **domótica**. Existem sensores, decisores e atuadores que se ligam a um servidor central, o **IscoT**, um *message broker* que gere toda a comunicação do sistema distribuído, usando um protocolo próprio.

---

## Arquitetura

O servidor mantém **filas de eventos por tópico**. Os clientes ligam-se remotamente e publicam e/ou consomem eventos.

```
Sensores ──(SensorEvent)──► IscoT ──(SensorEvent)──► Decisores
                              ▲                           │
                              └───(HighLevelOrderEvent)───┘
                              │
                              └──(HighLevelOrderEvent)──► Atuadores
```

| Cliente | Publica | Consome |
|---------|---------|---------|
| **Sensor** | `SensorEvent` | Nada |
| **Decisor** | `HighLevelOrderEvent`, `ConsumptionAck` | `SensorEvent` |
| **Atuador** | `ReceptionConfirmationMessage` | `HighLevelOrderEvent` |

### Tipos de cliente e áreas

- **Tipos** (enum `Type`): `SENSOR`, `DECIDER`, `ACTUATOR`
- **Áreas** (enum `Areas`): `LivingRoom`, `BedRoom`, `Kitchen`, `WC`, `Garden`

### Hierarquia de eventos

```
Event (abstrata)
├── RegistrationEvent                  # registo inicial do cliente
├── SensorEvent
│   ├── GroundMoistureSensorEvent
│   ├── HumiditySensorEvent
│   ├── LightSensorEvent
│   └── TemperatureSensorEvent
├── HighLevelOrderEvent
│   ├── AreaIrrigationOrderEvent
│   ├── AreaLightingOrderEvent
│   ├── AreaTemperatureOrderEvent
│   └── AreaVentilationOrderEvent
├── ConsumptionAck                     # confirmação de consumo de uma leitura (fase 7)
└── ReceptionConfirmationMessage       # confirmação de execução de uma ordem, OK/NOK (fase 8)
```

---

## Funcionamento

### Servidor
- Cada cliente tem uma **thread dedicada** no servidor, que gere o envio e a receção de eventos.
- Atribui a cada cliente um **identificador de dispositivo único** em todo o sistema.
- **Recusa a ligação** se o tipo de cliente não existir.
- Publica os eventos nos tópicos correspondentes e gere as filas de cada tópico.

### Ciclo de vida de um evento
1. **Publicação** — o evento entra na fila do seu tópico e só é consumido quando chega à cabeça da fila.
2. **Consumo** — o servidor regista, com um `ModifiedCountdownLatch`, que clientes já consultaram o evento.
3. **Remoção** — o evento sai da fila quando todos os clientes subscritos confirmarem o consumo, ou após um tempo de espera pré-definido.
4. **Próximo evento** — o servidor avança para o evento seguinte do tópico. Se a fila esgotar, os atuadores esperam até haver novo evento.

### Mecanismos de coordenação
Todos os mecanismos de coordenação são **desenvolvidos pelo grupo**, sem usar os equivalentes da biblioteca padrão do Java.

```java
public class ModifiedCountdownLatch {
    public ModifiedCountdownLatch(int count);
    public synchronized void countdown();
    public synchronized void await(int waitPeriod) throws InterruptedException;
}
```

### Clientes
No arranque, o cliente liga-se automaticamente ao servidor e indica o seu tipo e a área da casa onde opera. Os atuadores subscrevem o tópico e a área adequados ao(s) dispositivo(s) que controlam.

### Automações demonstradas na GUI
- **Luz baixa** → o decisor ordena ligar as luzes e espera que todos os atuadores de iluminação acendam a lâmpada.
- **Ar húmido** → o decisor de ventilação emite uma ordem; os atuadores ligam ventiladores ou o ar condicionado em modo ventilação, **apenas se não estiver já em aquecimento ou arrefecimento**.
- **Solo seco** → o decisor de rega emite uma ordem de irrigação; os atuadores ligam a irrigação do jardim.
- **Temperatura acima do limite** → liga-se o ar condicionado, para aquecer ou arrefecer.

### Histórico de ações
Cada atuador mantém um histórico, consultável pelo utilizador, de todas as ações tomadas desde que foi ligado. Exemplo: `Lâmpada desligada - HH:MM:SS`.

### Extra: confirmações de execução
Depois de processar cada ordem, o atuador envia ao servidor uma `ReceptionConfirmationMessage` com o ID da ordem, o seu `deviceId` e um `Status` (`OK` se executou, `NOK` se deu erro ou se a ordem não era do seu tipo). Para as ordens, esta confirmação substitui o `ConsumptionAck` da fase 7 e faz `countdown` no mesmo latch.

O servidor guarda, para cada ordem em entrega, o latch e a lista de NOK (`EntregaPendente`) e, depois do `await`, regista um de três resultados:
- `consumido por todos com sucesso`
- `concluído com NOK de: [...]`
- `timeout: faltaram N confirmação(ões)`

```json
{
  "event": "evento-recebido",
  "deviceId": "id-do-cliente-atuador",
  "status": "OK" // ou "NOK"
}
```

---

## Estrutura do repositório

```
IscoT_PCD/
├── src/iscot/     # Código-fonte (servidor, clientes, eventos, GUI)
├── .gitignore
└── README.md
```

## Requisitos

- Java (JDK) 8 ou superior

## Compilar e executar

Compilar, a partir da raiz do repositório:

```bash
javac -encoding UTF-8 -d bin src/iscot/*/*.java src/iscot/client/gui/*.java
```

Arrancar primeiro o servidor e depois os clientes, cada um no seu terminal:

```bash
# Servidor
java -cp bin iscot.server.Server <PORTO>

# Clientes
java -cp bin iscot.client.<Classe> <IP> <PORTO> <Area> <Tipo>
```

| Tipo | Classes |
|------|---------|
| `SENSOR` | `LightSensor`, `TemperatureSensor`, `HumiditySensor`, `GroundMoistureSensor` |
| `DECIDER` | `LightDecider`, `TemperatureDecider`, `VentilationDecider`, `IrrigationDecider` |
| `ACTUATOR` | `Light`, `AirConditioner`, `Ventilator`, `Irrigation` |

Exemplo (iluminação da cozinha):

```bash
java -cp bin iscot.server.Server 8080
java -cp bin iscot.client.Light localhost 8080 KITCHEN ACTUATOR
java -cp bin iscot.client.LightDecider localhost 8080 KITCHEN DECIDER
java -cp bin iscot.client.LightSensor localhost 8080 KITCHEN SENSOR
```

---

## Fases de desenvolvimento

- [x] **Fase 1** — GUI: componentes gráficos dos sensores e atuadores
- [x] ~~Fase 2~~ — suprimida (já resolvida no código base através dos enums `Areas` e `Type`)
- [x] **Fase 3** — Representação de eventos nas janelas da GUI (eventos de exemplo nos atuadores; eventos gerados pelos sensores apresentados na consola)
- [x] **Fase 4** — Servidor e ligação inicial dos clientes (modelo cliente-servidor)
- [x] **Fase 5** — Troca de eventos entre clientes e servidor (canais de objetos)
- [x] **Fase 6** — Troca simples de eventos (1 sensor, 1 decisor, 1 atuador)
- [x] **Fase 7** — Consulta dos eventos com `ModifiedCountdownLatch` por tópico
- [x] **Fase 8 (extra)** — Consumo confirmado dos eventos de alto nível

## Autores

- Bruno Frasco - 129856
- Rafael Passinhas - 129881

Unidade curricular: Programação Concorrente e Distribuída (PCD) — ISCTE, 2026/27
