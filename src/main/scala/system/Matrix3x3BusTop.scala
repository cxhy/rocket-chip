package freechips.rocketchip.system

import chisel3._

import org.chipsalliance.cde.config.Parameters
import org.chipsalliance.diplomacy.lazymodule._

import freechips.rocketchip.diplomacy.AddressSet
import freechips.rocketchip.tilelink._

class Matrix3x3Bus(txns: Int = 64)(implicit p: Parameters) extends LazyModule {
  private case class SlaveCfg(
    name: String,
    address: AddressSet,
    beatBytes: Int)

  private val slaves = Seq(
    SlaveCfg("s0", AddressSet(0x0000, 0x0fff), beatBytes = 4),
    SlaveCfg("s1", AddressSet(0x1000, 0x0fff), beatBytes = 8),
    SlaveCfg("s2", AddressSet(0x2000, 0x0fff), beatBytes = 16))

  private val masterBeatBytes = Seq(4, 8, 16)
  private val xbarBeatBytes = 8

  private val masterVisibleSlaves = Seq(
    Seq(0, 1),
    Seq(1, 2),
    Seq(0, 2))

  private def selectOnly(indices: Seq[Int]): TLFilter.ManagerFilter = { manager =>
    val visible = indices.map(slaves(_).address)
    val filtered = manager.address.flatMap { address =>
      visible.flatMap(_.intersect(address))
    }

    if (filtered.isEmpty) None else Some(manager.v1copy(address = filtered))
  }

  private val xbar = LazyModule(new TLXbar(nameSuffix = Some("matrix3x3")))

  private val fuzzers = masterVisibleSlaves.zipWithIndex.map { case (visibleSlaves, i) =>
    val fuzzer = LazyModule(new TLFuzzer(txns, inFlight = 4))

    xbar.node :=
      TLFilter(mfilter = selectOnly(visibleSlaves)) :=
      TLWidthWidget(masterBeatBytes(i)) :=
      fuzzer.node

    fuzzer
  }

  private val rams = slaves.map { slave =>
    val ram = LazyModule(new TLRAM(
      address = slave.address,
      beatBytes = slave.beatBytes,
      devName = Some(slave.name)))

    ram.node :=
      TLFragmenter(slave.beatBytes, 64) :=
      TLWidthWidget(xbarBeatBytes) :=
      xbar.node

    ram
  }

  override lazy val module = new Matrix3x3BusModuleImp(this)

  class Matrix3x3BusModuleImp(outer: Matrix3x3Bus) extends LazyModuleImp(outer) {
    val io = IO(new Bundle {
      val finished = Output(Bool())
    })

    io.finished := fuzzers.map(_.module.io.finished).reduce(_ && _)
  }
}

class Matrix3x3BusTop()(implicit p: Parameters) extends Module {
  val io = IO(new Bundle {
    val finished = Output(Bool())
  })

  private val bus = LazyModule(new Matrix3x3Bus(txns = 64))
  private val dut = Module(bus.module)

  io.finished := dut.io.finished
}
